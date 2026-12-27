# Disable the login page (temporary)

## Goal
Open the app directly, with no sign-in page, until the owner asks to turn it back on.

## Rules
- Apply only the changes in the diff below. Do not redesign or refactor anything else.
- Do not delete `AuthScreen.kt` or any Firebase code or config.
- Do not change the package name, application ID or saved data format.
- The diff was made against commit c2fdf10. If a line has moved, match by the surrounding code.

## What changes
- New `data/AuthMode.kt` with `LOGIN_REQUIRED = false`.
- Without an account, the app uses a local "guest" id. Data is saved only on the device, with no cloud sync.
- Settings hides Account and Delete account for a guest.
- Reminders work for a guest too.
- Someone who is already signed in keeps using their account.

## Check after applying
1. Build the app and fix any compile errors.
2. Run `:app:testDebugUnitTest`.
3. Open the app: it must go straight to Today.
4. Add a task, close the app fully, open it again: the task must still be there.
5. List the files you changed, then stop.

## To turn login back on
In `data/AuthMode.kt` set `LOGIN_REQUIRED = true`. Guest data is not moved into the Google account, so use Settings > Back up to JSON first, then Restore from JSON after signing in.

## Diff
```diff
diff --git a/app/src/main/java/com/aistudio/lifetrackhub/data/AuthMode.kt b/app/src/main/java/com/aistudio/lifetrackhub/data/AuthMode.kt
new file mode 100644
index 0000000..cd2076e
--- /dev/null
+++ b/app/src/main/java/com/aistudio/lifetrackhub/data/AuthMode.kt
@@ -0,0 +1,17 @@
+package com.aistudio.lifetrackhub.data
+
+/**
+ * Temporary switch for the sign-in page.
+ * false = the app opens directly; without an account, data stays on this device.
+ * true  = the Google sign-in page is shown again.
+ */
+object AuthMode {
+    const val LOGIN_REQUIRED = false
+    const val GUEST_USER_ID = "local_guest"
+
+    /** Id the app should use for stored data, or null when the sign-in page must be shown. */
+    fun activeUserId(signedInUid: String?, loginRequired: Boolean = LOGIN_REQUIRED): String? =
+        signedInUid ?: GUEST_USER_ID.takeUnless { loginRequired }
+
+    fun isGuest(userId: String): Boolean = userId == GUEST_USER_ID
+}
diff --git a/app/src/main/java/com/aistudio/lifetrackhub/data/notifications/LifeTrackReminderWorker.kt b/app/src/main/java/com/aistudio/lifetrackhub/data/notifications/LifeTrackReminderWorker.kt
index c89e3f9..5070445 100644
--- a/app/src/main/java/com/aistudio/lifetrackhub/data/notifications/LifeTrackReminderWorker.kt
+++ b/app/src/main/java/com/aistudio/lifetrackhub/data/notifications/LifeTrackReminderWorker.kt
@@ -16,6 +16,7 @@ import androidx.work.ExistingPeriodicWorkPolicy
 import androidx.work.PeriodicWorkRequestBuilder
 import androidx.work.WorkManager
 import androidx.work.WorkerParameters
+import com.aistudio.lifetrackhub.data.AuthMode
 import com.aistudio.lifetrackhub.LifeTrackApplication
 import com.aistudio.lifetrackhub.MainActivity
 import com.aistudio.lifetrackhub.R
@@ -35,7 +36,7 @@ class LifeTrackReminderWorker(
         val prefs = app.preferencesStore.preferences.first()
         if (!prefs.taskRemindersEnabled) return Result.success()
 
-        val uid = Firebase.auth.currentUser?.uid ?: return Result.success()
+        val uid = AuthMode.activeUserId(Firebase.auth.currentUser?.uid) ?: return Result.success()
         val cached = app.localDataSource.loadUserData(uid) ?: return Result.success()
         val digest = ReminderDigestBuilder.build(cached)
         if (!digest.hasActionableItems) return Result.success()
diff --git a/app/src/main/java/com/aistudio/lifetrackhub/ui/AppShell.kt b/app/src/main/java/com/aistudio/lifetrackhub/ui/AppShell.kt
index 2fa13a1..e951ff4 100644
--- a/app/src/main/java/com/aistudio/lifetrackhub/ui/AppShell.kt
+++ b/app/src/main/java/com/aistudio/lifetrackhub/ui/AppShell.kt
@@ -73,6 +73,7 @@ import androidx.navigation.compose.NavHost
 import androidx.navigation.compose.composable
 import androidx.navigation.compose.currentBackStackEntryAsState
 import androidx.navigation.compose.rememberNavController
+import com.aistudio.lifetrackhub.data.AuthMode
 import com.aistudio.lifetrackhub.LifeTrackApplication
 import com.aistudio.lifetrackhub.data.AppPreferences
 import com.aistudio.lifetrackhub.domain.DateUtils
@@ -174,17 +175,18 @@ fun AppNavigation(
     }
 
     val user = currentUser
-    if (user == null) {
+    val userId = AuthMode.activeUserId(user?.uid)
+    if (userId == null) {
         AuthScreen()
     } else {
-        key(user.uid) {
+        key(userId) {
             val app = LocalContext.current.applicationContext as LifeTrackApplication
             val vm: LifeTrackViewModel = viewModel(
-                key = user.uid,
+                key = userId,
                 factory = viewModelFactory {
                     addInitializer(LifeTrackViewModel::class) {
                         LifeTrackViewModel(
-                            userId = user.uid,
+                            userId = userId,
                             appContext = app,
                             localDataSource = app.localDataSource,
                             repository = app.repository,
@@ -205,7 +207,7 @@ fun AppNavigation(
 @OptIn(ExperimentalMaterial3Api::class)
 @Composable
 private fun AppShell(
-    user: FirebaseUser,
+    user: FirebaseUser?,
     viewModel: LifeTrackViewModel,
     onPreferencesChanged: (AppPreferences) -> Unit
 ) {
@@ -560,7 +562,7 @@ private fun AppShell(
                                     composable<HomeRoute> {
                                         TodayScreen(
                                             data = data,
-                                            userName = user.displayName,
+                                            userName = user?.displayName,
                                             use24Hour = preferences.use24HourTime,
                                             onToggleTask = viewModel::toggleTaskComplete,
                                             onToggleStar = viewModel::toggleTaskStar,
@@ -665,8 +667,9 @@ private fun AppShell(
                                     }
                                     composable<SettingsRoute> {
                                         SettingsScreen(
-                                            userEmail = user.email,
-                                            userName = user.displayName,
+                                            userEmail = user?.email,
+                                            userName = user?.displayName,
+                                            isSignedIn = user != null,
                                             syncState = syncState,
                                             preferences = preferences,
                                             onForceSync = viewModel::forceSync,
diff --git a/app/src/main/java/com/aistudio/lifetrackhub/ui/screens/SettingsScreen.kt b/app/src/main/java/com/aistudio/lifetrackhub/ui/screens/SettingsScreen.kt
index fe65e37..b5d2f0c 100644
--- a/app/src/main/java/com/aistudio/lifetrackhub/ui/screens/SettingsScreen.kt
+++ b/app/src/main/java/com/aistudio/lifetrackhub/ui/screens/SettingsScreen.kt
@@ -57,6 +57,7 @@ import kotlinx.coroutines.launch
 fun SettingsScreen(
     userEmail: String?,
     userName: String?,
+    isSignedIn: Boolean,
     syncState: SyncState,
     preferences: AppPreferences,
     onForceSync: () -> Unit,
@@ -121,7 +122,10 @@ fun SettingsScreen(
         AlertDialog(
             onDismissRequest = { showResetConfirm = false },
             title = { Text("Reset all data?") },
-            text = { Text("This clears all tasks, transactions, habits, notes, and check-ins synced to your account.") },
+            text = { Text(
+                    "This clears all tasks, transactions, habits, notes, and check-ins " +
+                        if (isSignedIn) "synced to your account." else "on this device."
+                ) },
             confirmButton = {
                 Button(
                     onClick = {
@@ -198,6 +202,7 @@ fun SettingsScreen(
     ) {
         // Account
         item {
+            if (!isSignedIn) return@item
             SectionHeader(title = "Account")
             ListItem(
                 headlineContent = {
@@ -415,6 +420,7 @@ fun SettingsScreen(
 
         // Delete account
         item {
+            if (!isSignedIn) return@item
             Spacer(Modifier.height(12.dp))
             SectionHeader(title = "Delete account")
             ListItem(
diff --git a/app/src/main/java/com/aistudio/lifetrackhub/viewmodel/LifeTrackViewModel.kt b/app/src/main/java/com/aistudio/lifetrackhub/viewmodel/LifeTrackViewModel.kt
index 9298614..32e0d69 100644
--- a/app/src/main/java/com/aistudio/lifetrackhub/viewmodel/LifeTrackViewModel.kt
+++ b/app/src/main/java/com/aistudio/lifetrackhub/viewmodel/LifeTrackViewModel.kt
@@ -4,6 +4,7 @@ import android.content.Context
 import androidx.lifecycle.ViewModel
 import androidx.lifecycle.viewModelScope
 import com.aistudio.lifetrackhub.data.AppPreferences
+import com.aistudio.lifetrackhub.data.AuthMode
 import com.aistudio.lifetrackhub.data.LifeTrackRepository
 import com.aistudio.lifetrackhub.data.LocalPreferencesStore
 import com.aistudio.lifetrackhub.data.local.PomodoroSessionEntity
@@ -81,9 +82,15 @@ class LifeTrackViewModel(
 
     private var currentData: UserAppData = SampleData.emptyData()
     private var recurringMaterialized = false
+    private val isGuest = AuthMode.isGuest(userId)
 
     init {
         viewModelScope.launch {
+            if (isGuest) {
+                loadGuestData()
+                return@launch
+            }
+
             // 1. Local-first: emit cached Room snapshot immediately
             val cached = runCatching { localDataSource.loadUserData(userId) }.getOrNull()
             if (cached != null) {
@@ -142,10 +149,40 @@ class LifeTrackViewModel(
         }
     }
 
+    // No account: the local Room database is the only copy of the data.
+    private suspend fun loadGuestData() {
+        _syncState.value = SyncState.Synced
+        val stored = try {
+            localDataSource.loadUserData(userId) ?: SampleData.emptyData()
+        } catch (ce: CancellationException) {
+            throw ce
+        } catch (e: Exception) {
+            // Do not show an empty app here: the next save would overwrite the stored data.
+            _uiState.value = UiState.Error(e.message ?: "Could not read data on this device")
+            return
+        }
+        val mat = FinanceEngine.materializeRecurringTransactions(stored.transactions, stored.recurringTransactions)
+        val loaded = stored.copy(
+            habits = stored.habits.map { HabitScoringEngine.recalculate(it) },
+            transactions = mat.transactions,
+            recurringTransactions = mat.recurringTransactions
+        )
+        currentData = loaded
+        _uiState.value = UiState.Success(loaded)
+        if (mat.changed) persist(loaded)
+    }
+
     private fun persist(next: UserAppData, quiet: Boolean = false) {
         val stamped = next.copy(lastUpdated = System.currentTimeMillis())
         currentData = stamped
         _uiState.value = UiState.Success(stamped)
+        if (isGuest) {
+            viewModelScope.launch {
+                runCatching { localDataSource.saveUserData(userId, stamped, pendingUpload = false) }
+                    .onFailure { _messageEvents.tryEmit("Could not save on this device") }
+            }
+            return
+        }
         _syncState.value = SyncState.Syncing
         viewModelScope.launch {
             // Save to Room immediately for local-first durability
@@ -168,6 +205,10 @@ class LifeTrackViewModel(
     }
 
     fun forceSync() {
+        if (isGuest) {
+            viewModelScope.launch { loadGuestData() }
+            return
+        }
         _syncState.value = SyncState.Syncing
         viewModelScope.launch {
             val localNow = runCatching { localDataSource.loadUserData(userId) }.getOrNull()
diff --git a/app/src/test/java/com/aistudio/lifetrackhub/AuthModeTest.kt b/app/src/test/java/com/aistudio/lifetrackhub/AuthModeTest.kt
new file mode 100644
index 0000000..64f71c0
--- /dev/null
+++ b/app/src/test/java/com/aistudio/lifetrackhub/AuthModeTest.kt
@@ -0,0 +1,24 @@
+package com.aistudio.lifetrackhub
+
+import com.aistudio.lifetrackhub.data.AuthMode
+import org.junit.Assert.assertEquals
+import org.junit.Assert.assertNull
+import org.junit.Test
+
+class AuthModeTest {
+    @Test
+    fun signedInUserKeepsOwnId() {
+        assertEquals("abc", AuthMode.activeUserId("abc", loginRequired = false))
+        assertEquals("abc", AuthMode.activeUserId("abc", loginRequired = true))
+    }
+
+    @Test
+    fun appOpensAsGuestWhenLoginIsOff() {
+        assertEquals(AuthMode.GUEST_USER_ID, AuthMode.activeUserId(null, loginRequired = false))
+    }
+
+    @Test
+    fun signInPageIsShownWhenLoginIsOn() {
+        assertNull(AuthMode.activeUserId(null, loginRequired = true))
+    }
+}
```
