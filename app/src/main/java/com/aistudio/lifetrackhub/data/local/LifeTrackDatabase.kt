package com.aistudio.lifetrackhub.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskEntity::class,
        TransactionEntity::class,
        RecurringTransactionEntity::class,
        ExamEntity::class,
        HabitEntity::class,
        NoteEntity::class,
        DailyMetricEntity::class,
        UserMetadataEntity::class,
        PomodoroSessionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LifeTrackDatabase : RoomDatabase() {
    abstract fun dao(): LifeTrackDao

    companion object {
        @Volatile
        private var INSTANCE: LifeTrackDatabase? = null

        fun getInstance(context: Context): LifeTrackDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LifeTrackDatabase::class.java,
                    "lifetrack_hub.db"
                ).build().also { INSTANCE = it }
            }
    }
}
