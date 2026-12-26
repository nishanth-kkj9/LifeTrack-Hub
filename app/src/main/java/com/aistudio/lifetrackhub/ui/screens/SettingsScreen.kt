package com.aistudio.lifetrackhub.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.lifetrackhub.data.AppPreferences
import com.aistudio.lifetrackhub.data.notifications.LifeTrackReminderWorker
import com.aistudio.lifetrackhub.ui.components.SectionCard
import com.aistudio.lifetrackhub.ui.components.signOutCompletely
import com.aistudio.lifetrackhub.viewmodel.SyncState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    userEmail: String?,
    userName: String?,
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
    val scope = rememberCoroutineScope()
    var showResetConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }
    var permissionDeniedNote by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onSetReminders(true)
        } else {
            permissionDeniedNote = true
            onSetReminders(false)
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

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset all data?") },
            text = { Text("This clears all tasks, transactions, habits, notes, and metrics synced to your account.") },
            confirmButton = {
                Button(
                    onClick = { onResetAll(); showResetConfirm = false },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") } }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false; deleteConfirmText = "" },
            title = { Text("Delete cloud account data") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Type DELETE to permanently remove your cloud records and sign out.")
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        singleLine = true,
                        label = { Text("Type DELETE") }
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete Permanently") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAccountDialog = false; deleteConfirmText = "" }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }

        // Account & Sync
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account & Cloud Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(userName?.ifBlank { "Google Account" } ?: "Google Account", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                    if (!userEmail.isNullOrBlank()) {
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val statusText = when (syncState) {
                        SyncState.Synced -> "Status: Synced with Firestore"
                        SyncState.Syncing -> "Status: Syncing..."
                        SyncState.OfflinePending -> "Status: Offline — queued for background sync"
                        is SyncState.Error -> "Status: ${syncState.message}"
                    }
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onForceSync, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.CloudSync, contentDescription = null)
                            Text("Sync Now", modifier = Modifier.padding(start = 6.dp))
                        }
                        OutlinedButton(
                            onClick = { scope.launch { signOutCompletely(context) } },
                            modifier = Modifier.weight(1f).testTag("sign_out_button")
                        ) {
                            Icon(Icons.Outlined.Logout, contentDescription = null)
                            Text("Sign Out", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
        }

        // Appearance & Preferences
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Preferences", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Theme", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("system" to "System", "light" to "Light", "dark" to "Dark").forEach { (id, label) ->
                            FilterChip(selected = preferences.themeMode == id, onClick = { onSetThemeMode(id) }, label = { Text(label) })
                        }
                    }
                    HorizontalDivider()
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("24-hour time format")
                        Switch(checked = preferences.use24HourTime, onCheckedChange = onSetUse24Hour)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Week starts on Monday")
                        Switch(checked = preferences.weekStartsOnMonday, onCheckedChange = onSetWeekStartsMonday)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily reminders")
                            Text(
                                "Offline digest of due tasks & habits",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = preferences.taskRemindersEnabled,
                            onCheckedChange = { wantEnabled ->
                                if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !LifeTrackReminderWorker.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    permissionDeniedNote = false
                                    onSetReminders(wantEnabled)
                                }
                            },
                            modifier = Modifier.testTag("reminders_toggle")
                        )
                    }
                    if (permissionDeniedNote) {
                        Text(
                            "Notification permission was denied. Enable it in Android App Settings to receive reminders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !LifeTrackReminderWorker.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSendTestReminder()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("test_reminder_button")
                    ) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = null)
                        Text("Send Reminder Preview", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        // Backup & Export
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Backup & Export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportJsonLauncher.launch("lifetrack-backup.json") }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Download, contentDescription = null)
                            Text("JSON", modifier = Modifier.padding(start = 6.dp))
                        }
                        OutlinedButton(onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Upload, contentDescription = null)
                            Text("Restore", modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { exportTxCsvLauncher.launch("lifetrack-transactions.csv") }, modifier = Modifier.weight(1f)) {
                            Text("Finances CSV")
                        }
                        OutlinedButton(onClick = { exportTasksCsvLauncher.launch("lifetrack-tasks.csv") }, modifier = Modifier.weight(1f)) {
                            Text("Tasks CSV")
                        }
                    }
                }
            }
        }

        // Data management & danger zone
        item {
            SectionCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Data Management", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onLoadSample, modifier = Modifier.weight(1f)) { Text("Load Sample") }
                        OutlinedButton(onClick = { showResetConfirm = true }, modifier = Modifier.weight(1f)) { Text("Reset Data") }
                    }
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = { showDeleteAccountDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                        Text("Delete Cloud Account Data", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
