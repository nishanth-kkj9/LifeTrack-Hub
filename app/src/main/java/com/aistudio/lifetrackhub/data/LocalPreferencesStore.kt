package com.aistudio.lifetrackhub.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.lifeTrackPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lifetrack_preferences"
)

data class AppPreferences(
    val use24HourTime: Boolean = false,
    val weekStartsOnMonday: Boolean = true,
    val themeMode: String = "system", // system, light, dark
    val taskRemindersEnabled: Boolean = true,
    val lastPaymentMethod: String = "UPI",
    val reminderPermissionAsked: Boolean = false,
    val tasksViewMode: String = "list" // list, kanban, matrix, schedule
)

class LocalPreferencesStore(private val context: Context) {
    private object Keys {
        val USE_24H = booleanPreferencesKey("use_24h_time")
        val WEEK_MON = booleanPreferencesKey("week_starts_monday")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val REMINDERS = booleanPreferencesKey("task_reminders_enabled")
        val LAST_PAYMENT = stringPreferencesKey("last_payment_method")
        val REMINDER_PERMISSION_ASKED = booleanPreferencesKey("reminder_permission_asked")
        val TASKS_VIEW_MODE = stringPreferencesKey("tasks_view_mode")
    }

    val preferences: Flow<AppPreferences> = context.lifeTrackPrefsDataStore.data.map { prefs ->
        AppPreferences(
            use24HourTime = prefs[Keys.USE_24H] ?: false,
            weekStartsOnMonday = prefs[Keys.WEEK_MON] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: "system",
            taskRemindersEnabled = prefs[Keys.REMINDERS] ?: true,
            lastPaymentMethod = prefs[Keys.LAST_PAYMENT] ?: "UPI",
            reminderPermissionAsked = prefs[Keys.REMINDER_PERMISSION_ASKED] ?: false,
            tasksViewMode = prefs[Keys.TASKS_VIEW_MODE] ?: "list"
        )
    }

    suspend fun setUse24HourTime(enabled: Boolean) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.USE_24H] = enabled }
    }

    suspend fun setWeekStartsOnMonday(monday: Boolean) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.WEEK_MON] = monday }
    }

    suspend fun setThemeMode(mode: String) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setTaskRemindersEnabled(enabled: Boolean) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.REMINDERS] = enabled }
    }

    suspend fun setLastPaymentMethod(method: String) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.LAST_PAYMENT] = method }
    }

    suspend fun setReminderPermissionAsked(asked: Boolean) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.REMINDER_PERMISSION_ASKED] = asked }
    }

    suspend fun setTasksViewMode(mode: String) {
        context.lifeTrackPrefsDataStore.edit { it[Keys.TASKS_VIEW_MODE] = mode }
    }
}
