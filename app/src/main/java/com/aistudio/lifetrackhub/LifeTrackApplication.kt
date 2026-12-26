package com.aistudio.lifetrackhub

import android.app.Application
import com.aistudio.lifetrackhub.data.LifeTrackRepository
import com.aistudio.lifetrackhub.data.LocalPreferencesStore
import com.aistudio.lifetrackhub.data.local.LifeTrackDatabase
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.data.sync.LifeTrackSyncWorker
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class LifeTrackApplication : Application() {
    lateinit var database: LifeTrackDatabase
        private set

    lateinit var localDataSource: RoomLocalDataSource
        private set

    lateinit var repository: LifeTrackRepository
        private set

    lateinit var preferencesStore: LocalPreferencesStore
        private set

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
    }
}
