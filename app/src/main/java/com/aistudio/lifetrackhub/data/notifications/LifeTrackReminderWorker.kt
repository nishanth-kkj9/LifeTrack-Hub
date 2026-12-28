package com.aistudio.lifetrackhub.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.aistudio.lifetrackhub.AppIntents
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.aistudio.lifetrackhub.MainActivity
import com.aistudio.lifetrackhub.R
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.domain.ReminderDigestBuilder
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class LifeTrackReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? LifeTrackApplication ?: return Result.failure()
        val isSnoozed = inputData.getBoolean(KEY_IS_SNOOZED, false)
        val prefs = app.preferencesStore.preferences.first()
        if (!isSnoozed && !prefs.taskRemindersEnabled) return Result.success()

        val uid = AuthMode.activeUserId(Firebase.auth.currentUser?.uid) ?: return Result.success()
        val cached = app.localDataSource.loadUserData(uid) ?: return Result.success()
        val digest = ReminderDigestBuilder.build(cached)
        if (!digest.hasActionableItems) return Result.success()

        showDigestNotification(
            context = applicationContext,
            title = digest.title,
            body = digest.body,
            firstTaskId = digest.firstTaskId
        )
        return Result.success()
    }

    companion object {
        const val CHANNEL_ID = "lifetrack_daily_reminders"
        private const val WORK_NAME = "lifetrack_daily_reminder_worker"
        private const val SNOOZE_WORK_NAME = "lifetrack_reminder_snooze_worker"
        private const val KEY_IS_SNOOZED = "is_snoozed"
        const val NOTIFICATION_ID = 4101
        private const val REQ_OPEN_TASKS = 4110
        private const val REQ_MARK_DONE = 4111
        private const val REQ_SNOOZE = 4112

        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Daily Reminders",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Offline daily summaries of due tasks and habits."
                }
                manager.createNotificationChannel(channel)
            }
        }

        fun hasNotificationPermission(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        }

        fun cancelNotification(context: Context) {
            runCatching {
                NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
            }
        }

        fun showDigestNotification(
            context: Context,
            title: String,
            body: String,
            firstTaskId: String? = null
        ): Boolean {
            if (!hasNotificationPermission(context)) return false
            ensureChannel(context)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                action = AppIntents.ACTION_OPEN_TASKS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                REQ_OPEN_TASKS,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_lifetrack)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)

            if (!firstTaskId.isNullOrBlank()) {
                val markDoneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_MARK_FIRST_DONE
                    putExtra(ReminderActionReceiver.EXTRA_TASK_ID, firstTaskId)
                }
                val markDonePending = PendingIntent.getBroadcast(
                    context,
                    REQ_MARK_DONE,
                    markDoneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(
                    0,
                    context.getString(R.string.notif_action_mark_first_done),
                    markDonePending
                )
            }

            val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ReminderActionReceiver.ACTION_SNOOZE_ONE_HOUR
            }
            val snoozePending = PendingIntent.getBroadcast(
                context,
                REQ_SNOOZE,
                snoozeIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                context.getString(R.string.notif_action_snooze_1h),
                snoozePending
            )

            return runCatching {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
                true
            }.getOrDefault(false)
        }

        internal fun computeInitialDelayMillis(
            now: ZonedDateTime = ZonedDateTime.now()
        ): Long {
            var next = now.withHour(9).withMinute(0).withSecond(0).withNano(0)
            if (!next.isAfter(now)) {
                next = next.plusDays(1)
            }
            return Duration.between(now, next).toMillis().coerceAtLeast(1_000L)
        }

        fun schedule(
            context: Context,
            policy: ExistingPeriodicWorkPolicy = ExistingPeriodicWorkPolicy.UPDATE
        ) {
            ensureChannel(context)
            val request = PeriodicWorkRequestBuilder<LifeTrackReminderWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(computeInitialDelayMillis(), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                policy,
                request
            )
        }

        fun scheduleSnoozeOneHour(context: Context) {
            ensureChannel(context)
            val request = OneTimeWorkRequestBuilder<LifeTrackReminderWorker>()
                .setInitialDelay(1, TimeUnit.HOURS)
                .setInputData(workDataOf(KEY_IS_SNOOZED to true))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                SNOOZE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            WorkManager.getInstance(context).cancelUniqueWork(SNOOZE_WORK_NAME)
        }
    }
}
