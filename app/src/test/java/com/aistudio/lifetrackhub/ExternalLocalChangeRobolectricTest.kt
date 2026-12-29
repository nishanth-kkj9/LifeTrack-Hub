package com.aistudio.lifetrackhub

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.aistudio.lifetrackhub.data.AuthMode
import com.aistudio.lifetrackhub.data.LifeTrackRepository
import com.aistudio.lifetrackhub.data.LocalPreferencesStore
import com.aistudio.lifetrackhub.data.local.LifeTrackDatabase
import com.aistudio.lifetrackhub.data.local.RoomLocalDataSource
import com.aistudio.lifetrackhub.domain.TaskItem
import com.aistudio.lifetrackhub.domain.TaskRecurrenceEngine
import com.aistudio.lifetrackhub.domain.UiState
import com.aistudio.lifetrackhub.domain.UserAppData
import com.aistudio.lifetrackhub.viewmodel.LifeTrackViewModel
import com.aistudio.lifetrackhub.viewmodel.SyncState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ExternalLocalChangeRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: LifeTrackDatabase
    private lateinit var localDataSource: RoomLocalDataSource
    private lateinit var repository: LifeTrackRepository
    private lateinit var preferencesStore: LocalPreferencesStore

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LifeTrackDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localDataSource = RoomLocalDataSource(database.dao())
        preferencesStore = LocalPreferencesStore(context)

        val app = FirebaseApp.getApps(context).firstOrNull() ?: FirebaseApp.initializeApp(
            context,
            FirebaseOptions.Builder()
                .setApplicationId("1:1234567890:android:abcdef123456")
                .setApiKey("test-api-key")
                .setProjectId("test-project")
                .build()
        )
        val firestore = FirebaseFirestore.getInstance(app, "test-db")
        val auth = FirebaseAuth.getInstance(app)
        repository = LifeTrackRepository(firestore, auth)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun pumpUntil(condition: () -> Boolean) {
        repeat(50) {
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            delay(20)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test
    fun guestViewModelReloadsExternalNotificationCompletionAndDoesNotOverwriteIt() = runBlocking {
        val uid = AuthMode.GUEST_USER_ID
        val t1 = TaskItem(id = "t1", title = "First task", dueDate = "2026-12-29", completed = false, status = "todo", updatedAt = 100L)
        val t2 = TaskItem(id = "t2", title = "Second task", dueDate = "2026-12-29", completed = false, status = "todo", updatedAt = 100L)
        localDataSource.saveUserData(uid, UserAppData(tasks = listOf(t1, t2), lastUpdated = 100L), pendingUpload = false)

        val externalChanges = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val vm = LifeTrackViewModel(
            userId = uid,
            appContext = context,
            localDataSource = localDataSource,
            repository = repository,
            preferencesStore = preferencesStore,
            externalLocalChanges = externalChanges
        )

        pumpUntil { vm.uiState.value is UiState.Success }
        val initialTasks = (vm.uiState.value as UiState.Success).data.tasks
        assertEquals(2, initialTasks.count { !it.completed })

        // Simulate ReminderActionReceiver completing t1 straight in Room and emitting external change
        val stored = localDataSource.loadUserData(uid)!!
        val doneResult = TaskRecurrenceEngine.completeTask(stored.tasks, stored.tasks.first { it.id == "t1" }, now = 500L)
        localDataSource.saveUserData(uid, stored.copy(tasks = doneResult.tasks, lastUpdated = 500L), pendingUpload = false)
        externalChanges.emit(uid)

        pumpUntil {
            val state = vm.uiState.value as? UiState.Success ?: return@pumpUntil false
            state.data.tasks.firstOrNull { it.id == "t1" }?.completed == true
        }

        assertTrue((vm.uiState.value as UiState.Success).data.tasks.first { it.id == "t1" }.completed)

        // Now complete t2 in the UI and verify t1 stays done in Room
        vm.toggleTaskComplete("t2")
        pumpUntil {
            val persisted = runBlocking { localDataSource.loadUserData(uid) } ?: return@pumpUntil false
            persisted.tasks.firstOrNull { it.id == "t2" }?.completed == true
        }

        val finalStored = localDataSource.loadUserData(uid)!!
        assertTrue(finalStored.tasks.first { it.id == "t1" }.completed)
        assertTrue(finalStored.tasks.first { it.id == "t2" }.completed)
    }

    @Test
    fun signedInViewModelReloadsLocalChangeAndMarksOfflinePending() = runBlocking {
        val uid = "signed-in-user"
        val task = TaskItem(id = "s1", title = "Cloud task", dueDate = "2026-12-29", completed = false, status = "todo", updatedAt = 100L)
        localDataSource.saveUserData(uid, UserAppData(tasks = listOf(task), lastUpdated = 100L), pendingUpload = false)

        val externalChanges = MutableSharedFlow<String>(extraBufferCapacity = 4)
        val vm = LifeTrackViewModel(
            userId = uid,
            appContext = context,
            localDataSource = localDataSource,
            repository = repository,
            preferencesStore = preferencesStore,
            externalLocalChanges = externalChanges
        )

        // Receiver marks s1 done with pendingUpload = true
        val doneTask = task.copy(completed = true, status = "done", completedAt = 200L, updatedAt = 200L)
        localDataSource.saveUserData(uid, UserAppData(tasks = listOf(doneTask), lastUpdated = 200L), pendingUpload = true)

        vm.reloadFromLocalStorage()

        val state = vm.uiState.value as UiState.Success
        assertTrue(state.data.tasks.first { it.id == "s1" }.completed)
        assertEquals(SyncState.OfflinePending, vm.syncState.value)
    }
}
