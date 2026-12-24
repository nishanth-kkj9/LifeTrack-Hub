package com.aistudio.lifetrackhub

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.lifetrackhub.data.local.LifeTrackDatabase
import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.domain.BudgetSettings
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TransactionItem
import com.aistudio.lifetrackhub.domain.UserAppData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class RoomPersistenceRobolectricTest {

    private lateinit var database: LifeTrackDatabase
    private lateinit var localDataSource: RoomLocalDataSource

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LifeTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localDataSource = RoomLocalDataSource(database.dao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveLoadAndMarkSyncedRoundTripsUserSnapshot() = runBlocking {
        val userId = "user-a"
        val snapshot = UserAppData(
            tasks = listOf(TaskItem(id = "t1", title = "Revise DBMS", dueDate = "2026-12-22", priority = "high", updatedAt = 1000L)),
            transactions = listOf(TransactionItem(id = "tx1", title = "Metro", amount = 45.0, type = "expense", category = "Transportation", date = "2026-12-20", updatedAt = 1000L)),
            budget = BudgetSettings(monthlyBudget = 8000.0, savingsGoal = 2000.0, rollover = true),
            lastUpdated = 1000L
        )

        localDataSource.saveUserData(userId, snapshot, pendingUpload = true)
        assertTrue(localDataSource.getPendingUpload(userId))

        val loaded = localDataSource.loadUserData(userId)
        assertNotNull(loaded)
        assertEquals(1, loaded!!.tasks.size)
        assertEquals("Revise DBMS", loaded.tasks.first().title)
        assertEquals(45.0, loaded.transactions.first().amount, 0.001)
        assertEquals(8000.0, loaded.budget.monthlyBudget, 0.001)
        assertTrue(loaded.budget.rollover)

        localDataSource.markSynced(userId, syncedAt = 2000L)
        assertFalse(localDataSource.getPendingUpload(userId))
    }

    @Test
    fun pomodoroSessionHistoryInsertObserveAndDelete() = runBlocking {
        val userId = "user-pomo"
        val s1 = PomodoroSessionEntity(
            userId = userId,
            id = "p1",
            taskId = "t1",
            taskTitle = "Operating Systems",
            mode = "work",
            durationMinutes = 25,
            completedAt = 5000L
        )
        val s2 = PomodoroSessionEntity(
            userId = userId,
            id = "p2",
            taskId = null,
            taskTitle = "Short Break",
            mode = "short_break",
            durationMinutes = 5,
            completedAt = 6000L
        )

        localDataSource.recordPomodoroSession(s1)
        localDataSource.recordPomodoroSession(s2)

        val list = localDataSource.observePomodoroSessions(userId).first()
        assertEquals(2, list.size)
        // Ordered newest first
        assertEquals("p2", list.first().id)

        localDataSource.deletePomodoroSession(userId, "p2")
        val afterDelete = localDataSource.observePomodoroSessions(userId).first()
        assertEquals(1, afterDelete.size)
        assertEquals("p1", afterDelete.first().id)
    }

    @Test
    fun clearAllForUserIsScopedByUserId() = runBlocking {
        localDataSource.saveUserData("u1", UserAppData(tasks = listOf(TaskItem(id = "t1", title = "U1 Task")), lastUpdated = 10L), pendingUpload = false)
        localDataSource.saveUserData("u2", UserAppData(tasks = listOf(TaskItem(id = "t2", title = "U2 Task")), lastUpdated = 10L), pendingUpload = false)

        localDataSource.clearAllForUser("u1")
        assertNull(localDataSource.loadUserData("u1"))
        assertNotNull(localDataSource.loadUserData("u2"))
    }

    @Test
    fun mergePrefersNewerTimestampAndPreservesTombstones() {
        val local = UserAppData(
            tasks = listOf(
                TaskItem(id = "t1", title = "Local New", updatedAt = 500L),
                TaskItem(id = "t2", title = "Deleted Remotely", updatedAt = 100L),
                TaskItem(id = "local-only", title = "Offline Task", updatedAt = 300L)
            ),
            lastUpdated = 500L
        )
        val remote = UserAppData(
            tasks = listOf(
                TaskItem(id = "t1", title = "Remote Old", updatedAt = 200L),
                TaskItem(id = "t2", title = "Deleted Remotely", updatedAt = 600L, deletedAt = 600L),
                TaskItem(id = "remote-only", title = "Cloud Task", updatedAt = 400L)
            ),
            lastUpdated = 600L
        )

        val merged = localDataSource.merge(local, remote)
        val byId = merged.tasks.associateBy { it.id }

        assertEquals(4, byId.size)
        assertEquals("Local New", byId.getValue("t1").title)
        assertEquals(600L, byId.getValue("t2").deletedAt)
        assertEquals("Offline Task", byId.getValue("local-only").title)
        assertEquals("Cloud Task", byId.getValue("remote-only").title)
        assertEquals(600L, merged.lastUpdated)
    }
}
