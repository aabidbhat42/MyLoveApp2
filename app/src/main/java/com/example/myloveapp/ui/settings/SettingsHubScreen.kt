package com.example.myloveapp.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.services.EncryptedLocalBackupService
import com.example.myloveapp.services.PhotoStorageService
import kotlinx.coroutines.launch

@Composable
fun SettingsHubScreen(
    onNotificationsClick: () -> Unit,
    onSleepClick: () -> Unit,
    onApiKeyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val backupService = remember {
        EncryptedLocalBackupService(
            context.applicationContext,
            CycleDatabase.getDatabase(context),
            PhotoStorageService(context.applicationContext)
        )
    }
    val scope = rememberCoroutineScope()

    var showExportDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }
    var exportPassword by remember { mutableStateOf("") }
    var confirmExportPassword by remember { mutableStateOf("") }
    var pendingExportPassword by remember { mutableStateOf("") }
    var restorePassword by remember { mutableStateOf("") }
    var selectedBackupUri by remember { mutableStateOf<Uri?>(null) }
    var backupInProgress by remember { mutableStateOf(false) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    var backupMessageIsError by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { destination ->
        val password = pendingExportPassword
        pendingExportPassword = ""
        if (destination != null && password.isNotEmpty()) {
            scope.launch {
                backupInProgress = true
                backupMessage = null
                try {
                    val summary = backupService.exportToUri(destination, password)
                    backupMessage = buildString {
                        append("Encrypted backup created. ")
                        append("${summary.cycles} cycle records, ")
                        append("${summary.moods} mood entries, ")
                        append("${summary.symptoms} symptom entries, ")
                        append("${summary.sleepEntries} sleep entries, ")
                        append("${summary.photos} photos and ")
                        append("${summary.specialDates} special dates included.")
                        if (summary.missingPhotoFiles > 0) {
                            append(" ${summary.missingPhotoFiles} photo records had no available image file and were omitted.")
                        }
                    }
                    backupMessageIsError = false
                } catch (e: Exception) {
                    backupMessage = e.message ?: "The encrypted backup could not be created."
                    backupMessageIsError = true
                } finally {
                    pendingExportPassword = ""
                    backupInProgress = false
                }
            }
        } else {
            pendingExportPassword = ""
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { source ->
        selectedBackupUri = source
        restorePassword = ""
        showRestoreDialog = source != null
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Manage daily care, reminders and app connections.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SettingsRow(
            title = "Notifications and reminders",
            description = "Rest, hydration and prayer reminder preferences",
            icon = Icons.Default.Notifications,
            onClick = onNotificationsClick
        )
        SettingsRow(
            title = "Sleep tracking",
            description = "Review sleep records and sleep routines",
            icon = Icons.Default.NightsStay,
            onClick = onSleepClick
        )
        SettingsRow(
            title = "AI connection",
            description = "Configure the API key used by the optional chat feature",
            icon = Icons.Default.Key,
            onClick = onApiKeyClick
        )

        Text("Private data", style = MaterialTheme.typography.titleMedium)
        SettingsRow(
            title = "Create encrypted backup",
            description = "Save records and memory photos to a password-protected file",
            icon = Icons.Default.Backup,
            onClick = {
                backupMessage = null
                exportPassword = ""
                confirmExportPassword = ""
                showExportDialog = true
            }
        )
        SettingsRow(
            title = "Restore encrypted backup",
            description = "Restore a previously created MyLoveApp backup",
            icon = Icons.Default.FolderOpen,
            onClick = {
                backupMessage = null
                restoreLauncher.launch(arrayOf("application/octet-stream", "*/*"))
            }
        )

        if (backupInProgress) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(
                "Working with your private backup…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        backupMessage?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (backupMessageIsError)
                        MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    text = message,
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (backupMessageIsError)
                        MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Privacy and storage", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Cycle, mood, symptom and sleep records, saved memory photos and special dates remain in this app's private storage. Android automatic backup is disabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Encrypted backups include those records and photos. They do not include your AI API key or notification and location preferences. Keep the backup password separately; it cannot be recovered by the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Optional AI chat sends the messages and conversation history you submit to DeepSeek's API. Avoid sharing information you do not want sent to that service.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = {
                showExportDialog = false
                exportPassword = ""
                confirmExportPassword = ""
            },
            title = { Text("Create encrypted backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Choose a password with at least 12 characters. It encrypts the backup on this device and is not saved by MyLoveApp."
                    )
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text("Backup password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = confirmExportPassword,
                        onValueChange = { confirmExportPassword = it },
                        label = { Text("Confirm password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = confirmExportPassword.isNotEmpty() &&
                            confirmExportPassword != exportPassword
                    )
                    Text(
                        "Keep this password safe. Without it, the backup cannot be restored.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupInProgress &&
                        exportPassword.length >= 12 &&
                        exportPassword == confirmExportPassword,
                    onClick = {
                        pendingExportPassword = exportPassword
                        exportPassword = ""
                        confirmExportPassword = ""
                        showExportDialog = false
                        exportLauncher.launch("MyLoveApp-encrypted-backup.mlbk")
                    }
                ) { Text("Choose save location") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showExportDialog = false
                        exportPassword = ""
                        confirmExportPassword = ""
                    }
                ) { Text("Cancel") }
            }
        )
    }

    if (showRestoreDialog && selectedBackupUri != null) {
        AlertDialog(
            onDismissRequest = {
                showRestoreDialog = false
                selectedBackupUri = null
                restorePassword = ""
            },
            title = { Text("Restore encrypted backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Restoring replaces the current cycle, mood, symptom, sleep, photo and special-date data on this device. The current data will not be merged."
                    )
                    Text(
                        "Choose the password used when this backup was created.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = { restorePassword = it },
                        label = { Text("Backup password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupInProgress && restorePassword.length >= 12,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    onClick = {
                        val source = selectedBackupUri
                        val password = restorePassword
                        showRestoreDialog = false
                        restorePassword = ""
                        if (source != null) {
                            scope.launch {
                                backupInProgress = true
                                backupMessage = null
                                try {
                                    val summary = backupService.restoreFromUri(source, password)
                                    backupMessage =
                                        "Restore complete: ${summary.cycles} cycles, " +
                                            "${summary.moods} moods, ${summary.symptoms} symptoms, " +
                                            "${summary.sleepEntries} sleep entries, ${summary.photos} photos " +
                                            "and ${summary.specialDates} special dates restored."
                                    backupMessageIsError = false
                                } catch (e: Exception) {
                                    backupMessage = e.message
                                        ?: "The backup could not be restored. Existing data was not intentionally replaced."
                                    backupMessageIsError = true
                                } finally {
                                    selectedBackupUri = null
                                    backupInProgress = false
                                }
                            }
                        } else {
                            selectedBackupUri = null
                        }
                    }
                ) { Text("Replace local data") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showRestoreDialog = false
                        selectedBackupUri = null
                        restorePassword = ""
                    }
                ) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    title: String,
    description: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
