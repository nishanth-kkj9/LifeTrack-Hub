package com.aistudio.lifetrackhub

import com.aistudio.lifetrackhub.domain.Subtask
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskRecurrenceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TaskRecurrenceEngineTest {

    private val today = LocalDate.of(2026, 12, 29) // Tuesday

    @Test
    fun nonRepeatingTaskDoesNotSpawnNextOccurrence() {
        val task = TaskItem(id = "t1", title = "One-off", dueDate = "2026-12-29", recurring = "none")
        val result = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 1000L, today = today)

        assertEquals(1, result.tasks.size)
        assertTrue(result.completedTask.completed)
        assertEquals("done", result.completedTask.status)
        assertNull(result.nextOccurrence)
    }

    @Test
    fun dailyTaskAdvancesPastTodayAndResetsFields() {
        val task = TaskItem(
            id = "task-daily",
            title = "Water plants",
            dueDate = "2026-12-25", // overdue by 4 days
            recurring = "daily",
            subtasks = listOf(Subtask("s1", "Balcony", completed = true)),
            actualMinutes = 20
        )
        val result = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 2000L, today = today)
        val next = result.nextOccurrence
        assertNotNull(next)
        assertEquals("2026-12-30", next!!.dueDate)
        assertEquals("task-daily-r-2026-12-30", next.id)
        assertFalse(next.completed)
        assertEquals("todo", next.status)
        assertNull(next.completedAt)
        assertNull(next.actualMinutes)
        assertFalse(next.subtasks.first().completed)
    }

    @Test
    fun dailyTaskWithoutDueDateStartsFromToday() {
        val task = TaskItem(id = "task-nodue", title = "Stretch", dueDate = "", recurring = "daily")
        val result = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 2000L, today = today)
        assertEquals("2026-12-30", result.nextOccurrence!!.dueDate)
    }

    @Test
    fun weekdaysTaskSkipsWeekend() {
        val friday = LocalDate.of(2026, 12, 25)
        val task = TaskItem(id = "task-wd", title = "Standup notes", dueDate = "2026-12-25", recurring = "weekdays")
        val result = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 2000L, today = friday)
        // Fri 25 -> skips Sat 26, Sun 27 -> Mon 28
        assertEquals("2026-12-28", result.nextOccurrence!!.dueDate)

        // Overdue Monday task completed on Saturday moves to next Monday
        val saturday = LocalDate.of(2026, 12, 26)
        val overdue = task.copy(dueDate = "2026-12-21")
        val overdueResult = TaskRecurrenceEngine.completeTask(listOf(overdue), overdue, now = 2000L, today = saturday)
        assertEquals("2026-12-28", overdueResult.nextOccurrence!!.dueDate)
    }

    @Test
    fun weeklyTaskAddsSevenDaysUntilAfterToday() {
        val task = TaskItem(id = "task-wk", title = "Weekly review", dueDate = "2026-12-10", recurring = "weekly")
        val result = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 2000L, today = today)
        // 12-10 -> 12-17 -> 12-24 -> 12-31
        assertEquals("2026-12-31", result.nextOccurrence!!.dueDate)
        assertEquals("task-wk-r-2026-12-31", result.nextOccurrence!!.id)
    }

    @Test
    fun monthlyTaskAdvancesByMonthAndPreservesEndOfMonthAnchor() {
        val march = LocalDate.of(2026, 3, 5)
        val janEnd = TaskItem(id = "task-mo", title = "Pay rent", dueDate = "2026-01-31", recurring = "monthly")
        val result = TaskRecurrenceEngine.completeTask(listOf(janEnd), janEnd, now = 2000L, today = march)
        // 2026-01-31 + 1m = 2026-02-28 (<= Mar 5), + 2m = 2026-03-31 (> Mar 5)
        assertEquals("2026-03-31", result.nextOccurrence!!.dueDate)
        assertEquals("task-mo-r-2026-03-31", result.nextOccurrence!!.id)
    }

    @Test
    fun completingTwiceDoesNotDuplicateAndChainedRepeatKeepsSeriesId() {
        val task = TaskItem(id = "task-1", title = "Journal", dueDate = "2026-12-29", recurring = "daily")
        val first = TaskRecurrenceEngine.completeTask(listOf(task), task, now = 1000L, today = today)
        val second = TaskRecurrenceEngine.completeTask(first.tasks, first.completedTask, now = 1500L, today = today)

        assertNull(second.nextOccurrence)
        assertEquals(2, second.tasks.size)

        // Complete the spawned occurrence on the next day -> id should stay rooted at task-1
        val spawned = first.nextOccurrence!!
        val nextDay = TaskRecurrenceEngine.completeTask(
            first.tasks,
            spawned,
            now = 3000L,
            today = LocalDate.of(2026, 12, 30)
        )
        assertEquals("task-1-r-2026-12-31", nextDay.nextOccurrence!!.id)
    }

    @Test
    fun undoRemovesSpawnedOccurrenceAndRestoresOriginalTask() {
        val original = TaskItem(
            id = "task-u",
            title = "Evening walk",
            dueDate = "2026-12-29",
            recurring = "daily",
            completed = false,
            status = "in_progress"
        )
        val completed = TaskRecurrenceEngine.completeTask(listOf(original), original, now = 1000L, today = today)
        assertEquals(2, completed.tasks.size)
        val spawnedId = completed.nextOccurrence!!.id

        val undone = TaskRecurrenceEngine.undoCompletion(
            tasks = completed.tasks,
            previousTask = original,
            spawnedOccurrenceId = spawnedId,
            restoreAt = 2000L
        )
        assertEquals(1, undone.size)
        val restored = undone.single()
        assertEquals("task-u", restored.id)
        assertFalse(restored.completed)
        assertEquals("in_progress", restored.status)
        assertNull(restored.completedAt)
    }
}
