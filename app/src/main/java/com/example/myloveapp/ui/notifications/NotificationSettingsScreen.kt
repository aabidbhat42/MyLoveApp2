package com.example.myloveapp.ui.notifications

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.myloveapp.models.NotificationPreference
import com.example.myloveapp.ui.notifications.TimePickerDialog
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationSettingsScreen(
    viewModel: NotificationSettingsViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    
    // Check notification permission
    val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true // Permission not needed for older versions
    }
    
    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        // Permission result handled automatically
    }
    
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Request notification permission if needed
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "⚠️ Notification Permission Required",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Please allow notifications to receive reminders and prayer times.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(onClick = { 
                            requestPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }) {
                            Text("Grant Permission")
                        }
                    }
                }
            }
            
            // Global toggle
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Enable Notifications",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Turn all notifications on or off",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                    }
                    Switch(
                        checked = uiState.notificationsEnabled,
                        onCheckedChange = { viewModel.toggleNotifications(it) }
                    )
                }
            }
            
            // Default notification preferences
            Text(
                text = "Default Reminders",
                style = MaterialTheme.typography.titleLarge
            )
            
            // Rest Reminder
            RestWaterNotificationCard(
                preferenceId = NotificationPreference.TYPE_REST,
                title = "Rest Reminder",
                message = "It's time to rest, my sunshine 🌙",
                defaultHour = 22,
                defaultMinute = 0,
                viewModel = viewModel,
                existingPrefs = uiState.preferences
            )
            
            // Water Reminder
            RestWaterNotificationCard(
                preferenceId = NotificationPreference.TYPE_WATER,
                title = "Water Reminder",
                message = "Don't forget your water, jaan 💧",
                defaultHour = 12,
                defaultMinute = 0,
                viewModel = viewModel,
                existingPrefs = uiState.preferences
            )
            
            // Prayer Times Section
            Text(
                text = "Prayer Times",
                style = MaterialTheme.typography.titleLarge
            )
            
            var prayerCity by remember(uiState.prayerCity) { mutableStateOf(uiState.prayerCity) }
            var prayerCountry by remember(uiState.prayerCountry) { mutableStateOf(uiState.prayerCountry) }

            Text(
                text = "Choose the location used to calculate your daily prayer times.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = prayerCity,
                onValueChange = { prayerCity = it },
                label = { Text("City") },
                placeholder = { Text("e.g. Srinagar") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = prayerCountry,
                onValueChange = { prayerCountry = it },
                label = { Text("Country") },
                placeholder = { Text("e.g. India") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Calculation: Karachi method · Hanafi Asr",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { viewModel.savePrayerLocation(prayerCity, prayerCountry) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Prayer Location")
            }

            Button(
                onClick = { viewModel.schedulePrayerNotifications() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Schedule Prayer Notifications")
            }
            
            // Error message
            uiState.error?.let { error ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        TextButton(onClick = { viewModel.clearError() }) {
                            Text("Dismiss")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RestWaterNotificationCard(
    preferenceId: String,
    title: String,
    message: String,
    defaultHour: Int,
    defaultMinute: Int,
    viewModel: NotificationSettingsViewModel,
    existingPrefs: List<NotificationPreference>
) {
    var showTimePicker by remember { mutableStateOf(false) }
    val existingPreference = existingPrefs.find { it.id == preferenceId }
    
    val currentPreference = existingPreference ?: NotificationPreference(
        id = preferenceId,
        enabled = false,
        title = title,
        message = message,
        hour = defaultHour,
        minute = defaultMinute
    )
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentPreference.title,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = currentPreference.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Time: ${String.format("%02d:%02d", currentPreference.hour, currentPreference.minute)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = currentPreference.enabled,
                    onCheckedChange = { enabled ->
                        viewModel.savePreference(
                            currentPreference.copy(enabled = enabled)
                        )
                    }
                )
            }
            
            OutlinedButton(
                onClick = { showTimePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Edit Time")
            }
        }
    }
    
    if (showTimePicker) {
        TimePickerDialog(
            initialHour = currentPreference.hour,
            initialMinute = currentPreference.minute,
            onTimeSelected = { hour, minute ->
                viewModel.savePreference(
                    currentPreference.copy(hour = hour, minute = minute)
                )
            },
            onDismiss = { showTimePicker = false }
        )
    }
}

