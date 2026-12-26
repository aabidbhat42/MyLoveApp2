package com.example.myloveapp.ui.sleep

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.*

/**
 * Main screen for sleep tracking and timer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTrackerScreen(
    viewModel: SleepTrackerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    val timerState by viewModel.timerState.collectAsState()
    val currentQuote by viewModel.currentQuote.collectAsState()
    val learnedHabits by viewModel.learnedHabits.collectAsState()
    
    var selectedTab by remember { mutableStateOf(0) }
    var showSleepTimePicker by remember { mutableStateOf(false) }
    var showWakeTimePicker by remember { mutableStateOf(false) }
    var sleepHour by remember { mutableStateOf(22) }
    var sleepMinute by remember { mutableStateOf(0) }
    var wakeHour by remember { mutableStateOf(6) }
    var wakeMinute by remember { mutableStateOf(0) }
    
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sleep Tracker") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("← Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp)
        ) {
            // Tab selector
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Timer") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Settings") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("History") }
                )
            }
            
            when (selectedTab) {
                0 -> SleepTimerTab(
                    timerState = timerState,
                    currentQuote = currentQuote,
                    onStartTimer = { minutes ->
                        viewModel.startSleepTimer(minutes)
                    },
                    onStopTimer = { viewModel.stopSleepTimer() },
                    onRefreshQuote = { viewModel.loadSleepQuote() },
                    modifier = Modifier.fillMaxSize()
                )
                1 -> SleepSettingsTab(
                    suggestedSleepTime = uiState.suggestedSleepTime,
                    suggestedWakeTime = uiState.suggestedWakeTime,
                    habitConfidence = uiState.habitConfidence,
                    learnedHabits = learnedHabits,
                    onScheduleSleep = { hour, minute, message ->
                        viewModel.scheduleSleepReminder(hour, minute, message)
                    },
                    onScheduleWake = { hour, minute, message ->
                        viewModel.scheduleWakeAlarm(hour, minute, message)
                    },
                    onCancelSleep = { viewModel.cancelSleepReminder() },
                    onCancelWake = { viewModel.cancelWakeAlarm() },
                    modifier = Modifier.fillMaxSize()
                )
                2 -> SleepHistoryTab(
                    sleepEntries = uiState.sleepEntries,
                    onLogSleep = { viewModel.logSleepTime() },
                    onLogWake = { viewModel.logWakeTime() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            
            // Error/Success messages
            uiState.error?.let { error ->
                LaunchedEffect(error) {
                    viewModel.clearError()
                }
            }
            
            uiState.successMessage?.let { message ->
                LaunchedEffect(message) {
                    viewModel.clearSuccessMessage()
                }
            }
        }
    }
}

/**
 * Sleep timer tab with quotes
 */
@Composable
fun SleepTimerTab(
    timerState: TimerState,
    currentQuote: String?,
    onStartTimer: (Int) -> Unit,
    onStopTimer: () -> Unit,
    onRefreshQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedDuration by remember { mutableStateOf(30) }
    
    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Quote display
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = Color(0xFFE8F5E9)
            )
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "🌙",
                    fontSize = 48.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = currentQuote ?: "Loading...",
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                TextButton(onClick = onRefreshQuote) {
                    Text("🔄 Refresh Quote")
                }
            }
        }
        
        // Timer controls
        if (!timerState.isRunning) {
            Text("Timer Duration:", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    FilterChip(
                        selected = selectedDuration == minutes,
                        onClick = { selectedDuration = minutes },
                        label = { Text("${minutes}m") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = { onStartTimer(selectedDuration) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Start Sleep Timer")
            }
        } else {
            val minutes = timerState.remainingSeconds / 60
            val seconds = timerState.remainingSeconds % 60
            Text(
                text = "${String.format("%02d", minutes)}:${String.format("%02d", seconds)}",
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold
            )
            Button(onClick = onStopTimer) {
                Text("Stop Timer")
            }
        }
    }
}

/**
 * Sleep settings tab
 */
@Composable
fun SleepSettingsTab(
    suggestedSleepTime: String?,
    suggestedWakeTime: String?,
    habitConfidence: String?,
    learnedHabits: com.example.myloveapp.data.models.SleepHabit?,
    onScheduleSleep: (Int, Int, String) -> Unit,
    onScheduleWake: (Int, Int, String) -> Unit,
    onCancelSleep: () -> Unit,
    onCancelWake: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // Learned habits card
            if (learnedHabits != null && suggestedSleepTime != null && suggestedWakeTime != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFE3F2FD)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "📊 Learned Sleep Habits",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Suggested Sleep Time: $suggestedSleepTime")
                        Text("Suggested Wake Time: $suggestedWakeTime")
                        habitConfidence?.let {
                            Text("Confidence: $it", fontSize = 12.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
        
        item {
            Text(
                text = "Sleep Reminder",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Schedule daily sleep reminder")
                    Button(
                        onClick = {
                            // Use suggested time or default
                            val (hour, minute) = suggestedSleepTime?.let { time ->
                                val parts = time.split(":")
                                Pair(parts[0].toIntOrNull() ?: 22, parts[1].toIntOrNull() ?: 0)
                            } ?: Pair(22, 0)
                            onScheduleSleep(hour, minute, "Close your eyes, my world. Tomorrow waits for you softly 🌙")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Schedule Sleep Reminder")
                    }
                    OutlinedButton(
                        onClick = onCancelSleep,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Reminder")
                    }
                }
            }
        }
        
        item {
            Text(
                text = "Wake Reminder",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Schedule a daily wake reminder")
                    Button(
                        onClick = {
                            val (hour, minute) = suggestedWakeTime?.let { time ->
                                val parts = time.split(":")
                                Pair(parts[0].toIntOrNull() ?: 6, parts[1].toIntOrNull() ?: 0)
                            } ?: Pair(6, 0)
                            onScheduleWake(hour, minute, "Good morning, my love 🌅 Time to wake up gently ✨")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Schedule Wake Reminder")
                    }
                    OutlinedButton(
                        onClick = onCancelWake,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel Reminder")
                    }
                }
            }
        }
        item {
            Text(
                text = "These use battery-friendly daily scheduling. Android may delay delivery, so they should not replace a dedicated alarm clock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Sleep history tab
 */
@Composable
fun SleepHistoryTab(
    sleepEntries: List<com.example.myloveapp.data.models.SleepEntry>,
    onLogSleep: () -> Unit,
    onLogWake: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onLogSleep,
                modifier = Modifier.weight(1f)
            ) {
                Text("Log Sleep")
            }
            Button(
                onClick = onLogWake,
                modifier = Modifier.weight(1f)
            ) {
                Text("Log Wake")
            }
        }
        
        Text(
            text = "Sleep History",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
        )
        
        if (sleepEntries.isEmpty()) {
            Text("No sleep entries yet. Start tracking your sleep!")
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sleepEntries) { entry ->
                    SleepEntryCard(entry = entry)
                }
            }
        }
    }
}

@Composable
fun SleepEntryCard(entry: com.example.myloveapp.data.models.SleepEntry) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = dateFormat.format(Date(entry.date)),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text("Sleep: ${timeFormat.format(Date(entry.sleepTime))}")
            entry.wakeTime?.let {
                Text("Wake: ${timeFormat.format(Date(it))}")
            }
            entry.sleepDuration?.let { duration ->
                val hours = duration / (60 * 60 * 1000)
                val minutes = (duration % (60 * 60 * 1000)) / (60 * 1000)
                Text("Duration: ${hours}h ${minutes}m")
            }
        }
    }
}

