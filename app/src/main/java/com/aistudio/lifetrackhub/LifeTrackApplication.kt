package com.aistudio.lifetrackhub

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import com.aistudio.lifetrackhub.data.LifeTrackRepository
import com.aistudio.lifetrackhub.data.LocalPreferencesStore
import com.aistudio.lifetrackhub.data.local.LifeTrackDatabase
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.data.sync.LifeTrackSyncWorker
import com.aistudio.lifetrackhub.widget.TodayTasksWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LifeTrackApplication : Application() {
    lateinit var database: LifeTrackDatabase
        private set

    lateinit var localDataSource: RoomLocalDataSource
        private set

    lateinit var repository: LifeTrackRepository
        private set

    lateinit var preferencesStore: LocalPreferencesStore
        private set

    private val _externalLocalChangeEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val externalLocalChangeEvents: SharedFlow<String> = _externalLocalChangeEvents.asSharedFlow()

    fun notifyExternalLocalChange(userId: String) {
        _externalLocalChangeEvents.tryEmit(userId)
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        database = LifeTrackDatabase.getInstance(this)
        localDataSource = RoomLocalDataSource(database.dao())
        val databaseId = getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(databaseId)
        repository = LifeTrackRepository(firestore, Firebase.auth)
        preferencesStore = LocalPreferencesStore(this)
        LifeTrackSyncWorker.schedulePeriodicSync(this)
        LifeTrackReminderWorker.ensureChannel(this)
        TodayTasksWidgetProvider.scheduleMidnightRefresh(this)
        TodayTasksWidgetProvider.refreshAll(this)
        appScope.launch {
            val prefs = runCatching { preferencesStore.preferences.first() }.getOrNull()
            if (prefs?.taskRemindersEnabled == true) {
                LifeTrackReminderWorker.schedule(
                    this@LifeTrackApplication,
                    ExistingPeriodicWorkPolicy.KEEP
                )
            }
        }
    }
}
