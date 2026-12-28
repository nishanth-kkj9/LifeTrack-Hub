package com.aistudio.lifetrackhub

/**
 * Intent action constants shared across launcher shortcuts, reminder notifications,
 * the home screen widget, and MainActivity/AppShell deep-link handling.
 */
object AppIntents {
    const val ACTION_OPEN_TASKS = "com.aistudio.lifetrackhub.action.OPEN_TASKS"
    const val ACTION_NEW_TASK = "com.aistudio.lifetrackhub.action.NEW_TASK"
    const val ACTION_ADD_EXPENSE = "com.aistudio.lifetrackhub.action.ADD_EXPENSE"
    const val ACTION_NEW_NOTE = "com.aistudio.lifetrackhub.action.NEW_NOTE"

    val ALL_LAUNCH_ACTIONS = setOf(
        ACTION_OPEN_TASKS,
        ACTION_NEW_TASK,
        ACTION_ADD_EXPENSE,
        ACTION_NEW_NOTE
    )
}
