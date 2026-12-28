package com.aistudio.lifetrackhub.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.data.sync.LifeTrackSyncWorker
import com.aistudio.lifetrackhub.widget.TodayTasksWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles reminder notification action buttons: completing the first open task
 * or snoozing the reminder for 1 hour.
 */
class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        when (action) {
            ACTION_SNOOZE_ONE_HOUR -> {
                LifeTrackReminderWorker.cancelNotification(context)
                LifeTrackReminderWorker.scheduleSnoozeOneHour(context)
            }
            ACTION_MARK_FIRST_DONE -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID)
                LifeTrackReminderWorker.cancelNotification(context)
                if (taskId.isNullOrBlank()) return

                val app = context.applicationContext as? LifeTrackApplication ?: return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val uid = AuthMode.activeUserId(Firebase.auth.currentUser?.uid) ?: return@launch
                        val isGuest = AuthMode.isGuest(uid)
                        val existing = app.localDataSource.loadUserData(uid) ?: return@launch
                        val now = System.currentTimeMillis()
                        var changed = false
                        val updatedTasks = existing.tasks.map { task ->
                            if (task.id == taskId && task.active && !task.completed) {
                                changed = true
                                task.copy(
                                    completed = true,
                                    status = "done",
                                    completedAt = now,
                                    updatedAt = now
                                )
                            } else {
                                task
                            }
                        }
                        if (changed) {
                            val updated = existing.copy(tasks = updatedTasks, lastUpdated = now)
                            app.localDataSource.saveUserData(uid, updated, pendingUpload = !isGuest)
                            if (!isGuest) {
                                LifeTrackSyncWorker.enqueueImmediateSync(context.applicationContext)
                            }
                            TodayTasksWidgetProvider.refreshAll(context.applicationContext)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_MARK_FIRST_DONE = "com.aistudio.lifetrackhub.action.NOTIF_MARK_FIRST_DONE"
        const val ACTION_SNOOZE_ONE_HOUR = "com.aistudio.lifetrackhub.action.NOTIF_SNOOZE_1H"
        const val EXTRA_TASK_ID = "extra_task_id"
    }
}
