package com.example.myloveapp.ui.cycle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.SymptomType
import com.example.myloveapp.data.models.getCyclePhase
import com.example.myloveapp.data.models.getDisplayName
import com.example.myloveapp.data.models.getDescription

/**
 * Main screen for cycle tracking and mood monitoring
 * Contains dashboard, calendar view, and logging options
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CycleTrackerScreen(
    cycleViewModel: CycleTrackerViewModel,
    moodViewModel: MoodMonitorViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cycleState by cycleViewModel.uiState.collectAsState()
    val cycleDisplay by cycleViewModel.currentCycleDisplay.collectAsState()
    val predictedMood by cycleViewModel.predictedMood.collectAsState()
    val dailyMessage by cycleViewModel.dailyMessage.collectAsState()
    val moodState by moodViewModel.uiState.collectAsState()
    val recentMoods by moodViewModel.recentMoods.collectAsState()
    val recentSymptoms by moodViewModel.recentSymptoms.collectAsState()
    val cycleSnackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableStateOf(0) }

    LaunchedEffect(cycleState.error, cycleState.successMessage) {
        val message = cycleState.error ?: cycleState.successMessage
        if (!message.isNullOrBlank()) {
            cycleSnackbarHostState.showSnackbar(message)
            if (cycleState.error != null) {
                cycleViewModel.clearError()
            } else {
                cycleViewModel.clearSuccessMessage()
            }
        }
    }
    
    // Surface mood logging feedback before clearing it from the ViewModel.
    LaunchedEffect(moodState.error, moodState.successMessage) {
        val message = moodState.error ?: moodState.successMessage
        if (!message.isNullOrBlank()) {
            cycleSnackbarHostState.showSnackbar(message)
            if (moodState.error != null) {
                moodViewModel.clearError()
            } else {
                moodViewModel.clearSuccessMessage()
            }
        }
    }
    
    Scaffold(
        snackbarHost = { SnackbarHost(cycleSnackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Cycle & Mood Tracker") },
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
                    text = { Text("Dashboard") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Log") }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("History") }
                )
            }
            
            // Content based on selected tab
            when (selectedTab) {
                0 -> DashboardTab(
                    cycleDisplay = cycleDisplay,
                    predictedMood = predictedMood,
                    dailyMessage = dailyMessage,
                    mlConfidence = cycleState.mlConfidence,
                    avgCycleLength = cycleState.avgCycleLength,
                    onLogPeriodStart = { date -> cycleViewModel.logPeriodStart(date) },
                    onLogPeriodEnd = { date -> cycleViewModel.logPeriodEnd(date) }
                )
                1 -> LogTab(
                    onLogMood = { type, notes, sleep, stress ->
                        moodViewModel.logMood(type, notes, sleep, stress)
                    },
                    onLogSymptom = { type, intensity ->
                        moodViewModel.logSymptom(type, intensity)
                    }
                )
                2 -> HistoryTab(
                    recentMoods = recentMoods,
                    recentSymptoms = recentSymptoms,
                    cycleHistory = cycleState.cycles,
                    onDeleteMood = { moodViewModel.deleteMood(it) },
                    onDeleteSymptom = { moodViewModel.deleteSymptom(it) }
                )
            }
        }
    }
}

/**
 * Dashboard tab showing cycle info, predictions, and daily message
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardTab(
    cycleDisplay: com.example.myloveapp.data.models.CycleDisplay?,
    predictedMood: Pair<MoodType, Double>?,
    dailyMessage: String?,
    mlConfidence: String,
    avgCycleLength: Int,
    onLogPeriodStart: (Long) -> Unit,
    onLogPeriodEnd: (Long) -> Unit
) {
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    val startDatePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    val endDatePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())

    if (showStartDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = startDatePickerState.selectedDateMillis != null,
                    onClick = {
                        startDatePickerState.selectedDateMillis?.let(onLogPeriodStart)
                        showStartDatePicker = false
                    }
                ) { Text("Save start date") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = startDatePickerState)
        }
    }

    if (showEndDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    enabled = endDatePickerState.selectedDateMillis != null,
                    onClick = {
                        endDatePickerState.selectedDateMillis?.let(onLogPeriodEnd)
                        showEndDatePicker = false
                    }
                ) { Text("Save end date") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = endDatePickerState)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // Daily message card
            dailyMessage?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFFFE5F1)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text(
                            text = "💌 Today's Message",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = message,
                            fontSize = 16.sp
                        )
                    }
                }
            }
        }
        
        item {
            // Cycle info card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFE8F5E9)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "📅 Cycle Information",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    if (cycleDisplay != null) {
                        Text(
                            text = "Day ${cycleDisplay.currentDay} of cycle",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Phase: ${cycleDisplay.phase.getDisplayName()}",
                            fontSize = 14.sp
                        )
                        Text(
                            text = cycleDisplay.phase.getDescription(),
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        cycleDisplay.nextPeriodPrediction?.let { nextPeriod ->
                            Text(
                                text = "Next period predicted: ${formatDate(nextPeriod)}",
                                fontSize = 14.sp,
                                color = Color.Gray
                            )
                        }
                    } else {
                        Text(
                            text = "No active cycle. Log period start to begin tracking.",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                startDatePickerState.selectedDateMillis = System.currentTimeMillis()
                                showStartDatePicker = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Start Period")
                        }
                        if (cycleDisplay != null && cycleDisplay.cycle.endDate == null) {
                            OutlinedButton(
                                onClick = {
                                    endDatePickerState.selectedDateMillis = System.currentTimeMillis()
                                    showEndDatePicker = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("End Period")
                            }
                        }
                    }
                }
            }
        }
        
        item {
            // Predicted mood card
            predictedMood?.let { (mood, confidence) ->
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
                            text = "🤖 AI Mood Prediction",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Predicted: ${mood.displayName}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Confidence: ${(confidence * 100).toInt()}%",
                            fontSize = 14.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = "Model confidence: $mlConfidence",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
        
        item {
            // Stats card
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "📊 Statistics",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Average Cycle Length: $avgCycleLength days",
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

/**
 * Log tab for entering moods and symptoms
 */
@Composable
fun LogTab(
    onLogMood: (MoodType, String, Float?, Int?) -> Unit,
    onLogSymptom: (SymptomType, Int) -> Unit
) {
    var selectedMood by remember { mutableStateOf<MoodType?>(null) }
    var notes by remember { mutableStateOf("") }
    var sleepHours by remember { mutableStateOf("") }
    var stressLevel by remember { mutableStateOf("") }
    var selectedSymptom by remember { mutableStateOf<SymptomType?>(null) }
    var intensity by remember { mutableStateOf(3) }
    
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Log Mood",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        
        item {
            // Mood selection
            Text("Select Mood:", fontSize = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            MoodType.entries.chunked(5).forEach { moodRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moodRow.forEach { mood ->
                        FilterChip(
                            selected = selectedMood == mood,
                            onClick = { selectedMood = mood },
                            label = { Text(mood.displayName, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        
        item {
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
        }
        
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = sleepHours,
                    onValueChange = { sleepHours = it },
                    label = { Text("Sleep Hours") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stressLevel,
                    onValueChange = { stressLevel = it },
                    label = { Text("Stress (1-5)") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        
        item {
            Button(
                onClick = {
                    selectedMood?.let { mood ->
                        val sleep = sleepHours.toFloatOrNull()
                        val stress = stressLevel.toIntOrNull()?.coerceIn(1, 5)
                        onLogMood(mood, notes, sleep, stress)
                        notes = ""
                        sleepHours = ""
                        stressLevel = ""
                        selectedMood = null
                    }
                },
                enabled = selectedMood != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Log Mood")
            }
        }
        
        item {
            Divider(modifier = Modifier.padding(vertical = 16.dp))
        }
        
        item {
            Text(
                text = "Log Symptom",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }
        
        item {
            Text("Select Symptom:", fontSize = 14.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SymptomType.entries.chunked(3).forEach { symptomRow ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    symptomRow.forEach { symptom ->
                        FilterChip(
                            selected = selectedSymptom == symptom,
                            onClick = { selectedSymptom = symptom },
                            label = { Text(symptom.displayName, fontSize = 12.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
        
        item {
            Text("Intensity: $intensity", fontSize = 14.sp)
            Slider(
                value = intensity.toFloat(),
                onValueChange = { intensity = it.toInt() },
                valueRange = 1f..5f,
                steps = 3
            )
        }
        
        item {
            Button(
                onClick = {
                    selectedSymptom?.let { symptom ->
                        onLogSymptom(symptom, intensity)
                        selectedSymptom = null
                        intensity = 3
                    }
                },
                enabled = selectedSymptom != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Log Symptom")
            }
        }
    }
}

/**
 * History tab showing recent moods and symptoms
 */
@Composable
fun HistoryTab(
    recentMoods: List<com.example.myloveapp.data.models.Mood>,
    recentSymptoms: List<com.example.myloveapp.data.models.Symptom>,
    cycleHistory: List<com.example.myloveapp.data.models.Cycle>,
    onDeleteMood: (com.example.myloveapp.data.models.Mood) -> Unit,
    onDeleteSymptom: (com.example.myloveapp.data.models.Symptom) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Recent Moods",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
        
        items(recentMoods) { mood ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mood.moodType.displayName,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (mood.notes.isNotEmpty()) {
                            Text(
                                text = mood.notes,
                                fontSize = 12.sp,
                                color = Color.Gray
                            )
                        }
                        Text(
                            text = formatDate(mood.date),
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                    TextButton(onClick = { onDeleteMood(mood) }) {
                        Text("Delete")
                    }
                }
            }
        }
        
        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Recent Symptoms",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
        }
        
        items(recentSymptoms) { symptom ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = symptom.symptomType.displayName,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Intensity: ${symptom.intensity}/5",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        Text(
                            text = formatDate(symptom.date),
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                    }
                    TextButton(onClick = { onDeleteSymptom(symptom) }) {
                        Text("Delete")
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Period History",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp
            )
            Text(
                text = "Your recorded periods, including records carried over from the previous tracker.",
                fontSize = 12.sp,
                color = Color.Gray
            )
        }

        if (cycleHistory.isEmpty()) {
            item {
                Text(
                    text = "No period history has been recorded yet.",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }
        } else {
            items(cycleHistory, key = { "cycle_history_${it.id}" }) { cycle ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Period started: ${formatDate(cycle.startDate)}",
                            fontWeight = FontWeight.SemiBold
                        )
                        cycle.endDate?.let {
                            Text(
                                text = "Period ended: ${formatDate(it)}",
                                fontSize = 13.sp
                            )
                        } ?: Text(
                            text = "End date not recorded",
                            fontSize = 13.sp,
                            color = Color.Gray
                        )
                        if (cycle.legacyMenstrualId != null) {
                            Text(
                                text = "Imported from previous tracker",
                                fontSize = 11.sp,
                                color = Color.Gray
                            )
                            val flowLabel = when (cycle.flowLevel) {
                                1 -> "Light"
                                2 -> "Medium"
                                3 -> "Heavy"
                                else -> "Not recorded"
                            }
                            Text(text = "Flow: $flowLabel", fontSize = 13.sp)
                            LegacyRecordFormatter.formatMood(cycle.legacyMood)?.let { mood ->
                                Text(text = "Mood: $mood", fontSize = 13.sp)
                            }
                            LegacyRecordFormatter.formatSymptoms(cycle.legacySymptomsJson)?.let { symptoms ->
                                Text(text = "Symptoms: $symptoms", fontSize = 13.sp)
                            }
                            cycle.legacyNotes?.trim()?.takeIf { it.isNotEmpty() }?.let { notes ->
                                Text(text = "Notes: $notes", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Helper function to format date
 */
private fun formatDate(timestamp: Long): String {
    val date = java.util.Date(timestamp)
    val format = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
    return format.format(date)
}

