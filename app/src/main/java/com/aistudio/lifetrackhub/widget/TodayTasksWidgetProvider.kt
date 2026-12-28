package com.aistudio.lifetrackhub.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aistudio.lifetrackhub.AppIntents
import com.aistudio.lifetrackhub.LifeTrackApplication
import com.aistudio.lifetrackhub.MainActivity
import com.aistudio.lifetrackhub.R
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.domain.DateUtils
import com.aistudio.lifetrackhub.domain.ReminderDigestBuilder
import com.aistudio.lifetrackhub.domain.TaskItem
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Plain RemoteViews home screen widget showing today's first 3 open tasks and an add button.
 * Uses light/dark color resources automatically via res/values and res/values-night.
 */
class TodayTasksWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        scheduleMidnightRefresh(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
        scheduleMidnightRefresh(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        updateAllSync(context.applicationContext)
                    } finally {
                        pendingResult.finish()
                    }
                }
                scheduleMidnightRefresh(context)
            }
        }
    }

    companion object {
        private const val MIDNIGHT_WORK_NAME = "lifetrack_widget_midnight_refresh"
        private const val REQ_OPEN_TASKS = 5201
        private const val REQ_NEW_TASK = 5202

        private val ROW_IDS = intArrayOf(
            R.id.widget_task_row_1,
            R.id.widget_task_row_2,
            R.id.widget_task_row_3
        )
        private val TITLE_IDS = intArrayOf(
            R.id.widget_task_title_1,
            R.id.widget_task_title_2,
            R.id.widget_task_title_3
        )
        private val META_IDS = intArrayOf(
            R.id.widget_task_meta_1,
            R.id.widget_task_meta_2,
            R.id.widget_task_meta_3
        )

        fun refreshAll(context: Context) {
            val appContext = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch {
                updateAllSync(appContext)
            }
        }

        internal suspend fun updateAllSync(context: Context) {
            val manager = runCatching { AppWidgetManager.getInstance(context) }.getOrNull() ?: return
            val component = ComponentName(context, TodayTasksWidgetProvider::class.java)
            val ids = runCatching { manager.getAppWidgetIds(component) }.getOrNull() ?: return
            if (ids.isEmpty()) return
            updateWidgetsNow(context, manager, ids)
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val todayStr = DateUtils.todayString()
            val allTasks = loadTasks(context)
            val todayOpen = ReminderDigestBuilder.pickTodayOpenTasks(allTasks, todayStr)
            val views = buildRemoteViews(context, todayOpen, todayStr)
            appWidgetIds.forEach { widgetId ->
                runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
            }
        }

        private suspend fun loadTasks(context: Context): List<TaskItem> {
            val app = context.applicationContext as? LifeTrackApplication ?: return emptyList()
            val uid = runCatching { AuthMode.activeUserId(Firebase.auth.currentUser?.uid) }.getOrNull()
                ?: return emptyList()
            return runCatching { app.localDataSource.loadUserData(uid)?.tasks.orEmpty() }
                .getOrDefault(emptyList())
        }

        private fun buildRemoteViews(
            context: Context,
            openTasks: List<TaskItem>,
            todayStr: String
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_today_tasks)

            val openTasksIntent = Intent(context, MainActivity::class.java).apply {
                action = AppIntents.ACTION_OPEN_TASKS
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openTasksPending = PendingIntent.getActivity(
                context,
                REQ_OPEN_TASKS,
                openTasksIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openTasksPending)

            val addTaskIntent = Intent(context, MainActivity::class.java).apply {
                action = AppIntents.ACTION_NEW_TASK
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addTaskPending = PendingIntent.getActivity(
                context,
                REQ_NEW_TASK,
                addTaskIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_button, addTaskPending)

            val subtitle = when (openTasks.size) {
                0 -> "No open tasks due"
                1 -> "1 open task"
                else -> "${openTasks.size} open tasks"
            }
            views.setTextViewText(R.id.widget_subtitle, subtitle)

            val topThree = openTasks.take(3)
            if (topThree.isEmpty()) {
                views.setViewVisibility(R.id.widget_empty_text, View.VISIBLE)
                ROW_IDS.forEach { views.setViewVisibility(it, View.GONE) }
            } else {
                views.setViewVisibility(R.id.widget_empty_text, View.GONE)
                val overdueColor = ContextCompat.getColor(context, R.color.widget_overdue)
                val mutedColor = ContextCompat.getColor(context, R.color.widget_on_surface_variant)

                ROW_IDS.indices.forEach { index ->
                    val task = topThree.getOrNull(index)
                    if (task == null) {
                        views.setViewVisibility(ROW_IDS[index], View.GONE)
                    } else {
                        views.setViewVisibility(ROW_IDS[index], View.VISIBLE)
                        views.setTextViewText(TITLE_IDS[index], task.title)

                        val isOverdue = task.dueDate.isNotBlank() && task.dueDate < todayStr
                        val meta = buildTaskMeta(context, task, isOverdue)
                        if (meta.isBlank()) {
                            views.setViewVisibility(META_IDS[index], View.GONE)
                        } else {
                            views.setViewVisibility(META_IDS[index], View.VISIBLE)
                            views.setTextViewText(META_IDS[index], meta)
                            views.setTextColor(META_IDS[index], if (isOverdue) overdueColor else mutedColor)
                        }
                    }
                }
            }

            return views
        }

        private fun buildTaskMeta(context: Context, task: TaskItem, isOverdue: Boolean): String {
            val parts = mutableListOf<String>()
            if (isOverdue) {
                parts.add(context.getString(R.string.widget_overdue_prefix))
            }
            val time = task.dueTime?.trim().orEmpty()
            if (time.isNotEmpty()) {
                parts.add(time)
            }
            val priority = task.priority.trim().lowercase(Locale.ROOT)
            if (priority == "urgent" || priority == "high") {
                parts.add(priority.replaceFirstChar { it.titlecase(Locale.ROOT) })
            }
            return parts.joinToString(" · ")
        }

        internal fun computeDelayToNextMidnightMillis(
            now: ZonedDateTime = ZonedDateTime.now()
        ): Long {
            val next = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).plusMinutes(1)
            return Duration.between(now, next).toMillis().coerceAtLeast(60_000L)
        }

        fun scheduleMidnightRefresh(context: Context) {
            val request = OneTimeWorkRequestBuilder<MidnightWidgetRefreshWorker>()
                .setInitialDelay(computeDelayToNextMidnightMillis(), TimeUnit.MILLISECONDS)
                .build()
            runCatching {
                WorkManager.getInstance(context).enqueueUniqueWork(
                    MIDNIGHT_WORK_NAME,
                    ExistingWorkPolicy.REPLACE,
                    request
                )
            }
        }
    }
}

/**
 * Refreshes all placed home screen widgets shortly after midnight and chains the next day's run.
 */
class MidnightWidgetRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        TodayTasksWidgetProvider.updateAllSync(applicationContext)
        TodayTasksWidgetProvider.scheduleMidnightRefresh(applicationContext)
        return Result.success()
    }
}
