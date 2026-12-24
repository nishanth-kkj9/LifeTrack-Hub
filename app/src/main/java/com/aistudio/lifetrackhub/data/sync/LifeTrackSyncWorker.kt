package com.aistudio.lifetrackhub.data.sync

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class LifeTrackSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
        val app = applicationContext as? LifeTrackApplication ?: return Result.failure()
        val local = app.localDataSource
        val remote = app.repository

        return try {
            val localData = local.loadUserData(uid)
            val remoteResult = remote.getUserData(uid)
            val remoteData = remoteResult.getOrElse {
                Log.w("LifeTrackSyncWorker", "Remote fetch failed; scheduling retry", it)
                return Result.retry()
            }

            if (localData == null) {
                local.saveUserData(uid, remoteData, pendingUpload = false, lastSyncedAt = System.currentTimeMillis())
                return Result.success()
            }

            val pending = local.getPendingUpload(uid)
            val merged = local.merge(localData, remoteData)
            if (pending || localData.lastUpdated > remoteData.lastUpdated) {
                remote.saveUserData(merged).getOrElse {
                    Log.w("LifeTrackSyncWorker", "Remote upload failed; scheduling retry", it)
                    return Result.retry()
                }
            }
            local.saveUserData(uid, merged, pendingUpload = false, lastSyncedAt = System.currentTimeMillis())
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e("LifeTrackSyncWorker", "Sync worker failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "lifetrack_periodic_sync"
        private const val ONE_TIME_WORK_NAME = "lifetrack_immediate_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<LifeTrackSyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediateSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<LifeTrackSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_TIME_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
