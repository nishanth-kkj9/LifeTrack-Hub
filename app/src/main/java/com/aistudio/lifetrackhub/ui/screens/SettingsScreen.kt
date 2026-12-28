package com.aistudio.lifetrackhub.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.ui.components.GroupedList
import com.aistudio.lifetrackhub.ui.components.SectionHeader
import com.aistudio.lifetrackhub.ui.components.signOutCompletely
import com.aistudio.lifetrackhub.viewmodel.SyncState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    userEmail: String?,
    userName: String?,
    isSignedIn: Boolean,
    syncState: SyncState,
    preferences: AppPreferences,
    onForceSync: () -> Unit,
    onLoadSample: () -> Unit,
    onResetAll: () -> Unit,
    onSetUse24Hour: (Boolean) -> Unit,
    onSetWeekStartsMonday: (Boolean) -> Unit,
    onSetThemeMode: (String) -> Unit,
    onSetReminders: (Boolean) -> Unit,
    onSendTestReminder: () -> Unit,
    exportJsonProvider: () -> String,
    exportTxCsvProvider: () -> String,
    exportTasksCsvProvider: () -> String,
    onImportJson: (String) -> Unit,
    onDeleteCloudAccount: (onDone: () -> Unit) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }
    var showDeleteAccountDialog by rememberSaveable { mutableStateOf(false) }
    var deleteConfirmText by rememberSaveable { mutableStateOf("") }
    var hasNotificationPermission by rememberSaveable {
        mutableStateOf(LifeTrackReminderWorker.hasNotificationPermission(context))
    }
    var notificationPermissionDenied by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = LifeTrackReminderWorker.hasNotificationPermission(context)
                hasNotificationPermission = granted
                if (granted) notificationPermissionDenied = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var pendingTestAfterPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            notificationPermissionDenied = false
            if (pendingTestAfterPermission) {
                pendingTestAfterPermission = false
                onSendTestReminder()
            } else {
                onSetReminders(true)
            }
        } else {
            notificationPermissionDenied = true
            pendingTestAfterPermission = false
            onSetReminders(false)
        }
    }

    fun openSystemNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                )
            }
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportJsonProvider().toByteArray()) }
            }
        }
    }
    val exportTxCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportTxCsvProvider().toByteArray()) }
            }
        }
    }
    val exportTasksCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(exportTasksCsvProvider().toByteArray()) }
            }
        }
    }
    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!raw.isNullOrBlank()) onImportJson(raw)
            }
        }
    }

    val colorScheme = MaterialTheme.colorScheme

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all data?") },
            text = { Text(
                    "This clears all tasks, transactions, habits, notes, and check-ins " +
                        if (isSignedIn) "synced to your account." else "on this device."
                ) },
            confirmButton = {
                Button(
                    onClick = {
                        onResetAll()
                        showResetConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error)
                ) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteAccountDialog = false
                deleteConfirmText = ""
            },
            title = { Text("Delete account data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type DELETE to permanently remove your cloud records and sign out.")
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        singleLine = true,
                        label = { Text("Type DELETE") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCloudAccount {
                            scope.launch { signOutCompletely(context) }
                        }
                        showDeleteAccountDialog = false
                        deleteConfirmText = ""
                    },
                    enabled = deleteConfirmText.trim() == "DELETE",
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
                    modifier = Modifier.testTag("delete_account_confirm_button")
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteAccountDialog = false
                        deleteConfirmText = ""
                    }
                ) { Text("Cancel") }
            }
        )
    }

    val syncStatusText = when (syncState) {
        SyncState.Synced -> "Synced"
        SyncState.Syncing -> "Syncing…"
        SyncState.OfflinePending -> "Offline — pending sync"
        is SyncState.Error -> syncState.message
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        // Account
        item {
            if (!isSignedIn) return@item
            SectionHeader(title = "Account")
            GroupedList(
                items = listOf(
                    {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = userName?.ifBlank { "Google account" } ?: "Google account",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            },
                            supportingContent = userEmail?.takeIf { it.isNotBlank() }?.let { email ->
                                {
                                    Text(
                                        text = email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.AccountCircle,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Sync now", style = MaterialTheme.typography.bodyLarge) },
                            supportingContent = {
                                Text(
                                    text = syncStatusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (syncState is SyncState.Error) colorScheme.error else colorScheme.onSurfaceVariant
                                )
                            },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.CloudSync,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onForceSync)
                                .testTag("settings_sync_now")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Sign out", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(
                                    Icons.Outlined.Logout,
                                    contentDescription = null,
                                    tint = colorScheme.onSurfaceVariant
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { scope.launch { signOutCompletely(context) } }
                                .testTag("sign_out_button")
                        )
                    }
                )
            )
            Spacer(Modifier.height(12.dp))
        }

        // Appearance
        item {
            SectionHeader(title = "Appearance")
            GroupedList(
                items = listOf {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Theme",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                                FilterChip(
                                    selected = preferences.themeMode == id,
                                    onClick = { onSetThemeMode(id) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("theme_chip_$id")
                                )
                            }
                        }
                    }
                }
            )
        }

        // Calendar and time
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = "Calendar and time")
            GroupedList(
                items = listOf(
                    {
                        ListItem(
                            headlineContent = { Text("24-hour time", style = MaterialTheme.typography.bodyLarge) },
                            trailingContent = {
                                Switch(
                                    checked = preferences.use24HourTime,
                                    onCheckedChange = onSetUse24Hour,
                                    modifier = Modifier.testTag("settings_24h_switch")
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetUse24Hour(!preferences.use24HourTime) }
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Week starts on Monday", style = MaterialTheme.typography.bodyLarge) },
                            trailingContent = {
                                Switch(
                                    checked = preferences.weekStartsOnMonday,
                                    onCheckedChange = onSetWeekStartsMonday,
                                    modifier = Modifier.testTag("settings_week_start_switch")
                                )
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSetWeekStartsMonday(!preferences.weekStartsOnMonday) }
                        )
                    }
                )
            )
        }

        // Notifications
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = "Notifications")
            val remindersActive = preferences.taskRemindersEnabled && hasNotificationPermission
            val toggleReminders: (Boolean) -> Unit = { wantEnabled ->
                if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !LifeTrackReminderWorker.hasNotificationPermission(context)
                ) {
                    pendingTestAfterPermission = false
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    notificationPermissionDenied = false
                    onSetReminders(wantEnabled)
                }
            }
            val showBlocked = notificationPermissionDenied || (preferences.taskRemindersEnabled && !hasNotificationPermission)
            val notificationRows = buildList<@Composable () -> Unit> {
                add {
                    ListItem(
                        headlineContent = { Text("Daily reminder", style = MaterialTheme.typography.bodyLarge) },
                        supportingContent = {
                            Text(
                                text = "Summary of due tasks and habits around 9 AM (approximate timing).",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = remindersActive,
                                onCheckedChange = toggleReminders,
                                modifier = Modifier.testTag("settings_reminders_switch")
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toggleReminders(!remindersActive) }
                    )
                }
                if (showBlocked) {
                    add {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Notifications are blocked. Allow them in Android settings to receive daily reminders.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.error
                            )
                            TextButton(
                                onClick = ::openSystemNotificationSettings,
                                modifier = Modifier.testTag("open_notification_settings_button")
                            ) {
                                Text("Open notification settings")
                            }
                        }
                    }
                }
                add {
                    ListItem(
                        headlineContent = { Text("Send test notification", style = MaterialTheme.typography.bodyLarge) },
                        leadingContent = {
                            Icon(
                                Icons.Outlined.NotificationsActive,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !LifeTrackReminderWorker.hasNotificationPermission(context)
                                ) {
                                    pendingTestAfterPermission = true
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onSendTestReminder()
                                }
                            }
                            .testTag("settings_test_reminder")
                    )
                }
            }
            GroupedList(items = notificationRows)
        }

        // Data
        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = "Data")
            GroupedList(
                items = listOf(
                    {
                        ListItem(
                            headlineContent = { Text("Back up to JSON", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.Download, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { exportJsonLauncher.launch("lifetrack-backup.json") }
                                .testTag("settings_backup_json")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Restore from JSON", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.Upload, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }
                                .testTag("settings_restore_json")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Export transactions CSV", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.TableChart, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { exportTxCsvLauncher.launch("lifetrack-transactions.csv") }
                                .testTag("settings_export_tx_csv")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Export tasks CSV", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.TableChart, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { exportTasksCsvLauncher.launch("lifetrack-tasks.csv") }
                                .testTag("settings_export_tasks_csv")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Load sample data", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.PlaylistAdd, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onLoadSample)
                                .testTag("settings_load_sample")
                        )
                    },
                    {
                        ListItem(
                            headlineContent = { Text("Reset all data", style = MaterialTheme.typography.bodyLarge) },
                            leadingContent = {
                                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, tint = colorScheme.onSurfaceVariant)
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showResetConfirm = true }
                                .testTag("settings_reset_data")
                        )
                    }
                )
            )
        }

        // Delete account
        item {
            if (!isSignedIn) return@item
            Spacer(Modifier.height(12.dp))
            SectionHeader(title = "Delete account")
            GroupedList(
                items = listOf {
                    ListItem(
                        headlineContent = {
                            Text(
                                text = "Delete cloud account data",
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.error
                            )
                        },
                        supportingContent = {
                            Text(
                                text = "Permanently removes your cloud records and signs you out.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant
                            )
                        },
                        leadingContent = {
                            Icon(
                                Icons.Outlined.DeleteForever,
                                contentDescription = null,
                                tint = colorScheme.error
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDeleteAccountDialog = true }
                            .testTag("settings_delete_account")
                    )
                }
            )
        }
    }
}
