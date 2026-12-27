package com.example.myloveapp.ui.cycle

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.services.CycleInsight
import com.example.myloveapp.services.FertileEstimate
import com.example.myloveapp.services.symptomLabel
import java.time.format.DateTimeFormatter
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.SymptomType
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
    var cycleUnlocked by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(cycleState.error, cycleState.successMessage, cycleState.initialSetupComplete) {
        val message = cycleState.error ?: cycleState.successMessage
        if (!message.isNullOrBlank()) {
            cycleSnackbarHostState.showSnackbar(message)
            when {
                cycleState.error != null && cycleState.initialSetupComplete -> cycleViewModel.clearError()
                cycleState.error == null -> cycleViewModel.clearSuccessMessage()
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
            if (cycleState.pinEnabled && !cycleUnlocked) {
                CyclePinGate(
                    error = pinError,
                    onUnlock = { pin ->
                        val message = cycleViewModel.unlockCycle(pin)
                        if (message == null) {
                            pinError = null
                            cycleUnlocked = true
                        } else {
                            pinError = message
                        }
                    }
                )
            } else TabRow(selectedTabIndex = selectedTab) {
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
            
            if (cycleState.pinEnabled && !cycleUnlocked) {
                return@Column
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> DashboardTab(
                    cycleDisplay = cycleDisplay,
                    predictedMood = predictedMood,
                    dailyMessage = dailyMessage,
                    mlConfidence = cycleState.mlConfidence,
                    avgCycleLength = cycleState.avgCycleLength,
                    typicalBleedingDays = cycleState.typicalBleedingDays,
                    cycles = cycleState.cycles,
                    fertile = cycleState.fertile,
                    inPmsWindow = cycleState.inPmsWindow,
                    suggestions = cycleState.insight?.suggestions.orEmpty(),
                    insightSummary = cycleState.insight?.summary,
                    recentMoods = recentMoods,
                    recentSymptoms = recentSymptoms,
                    remindersEnabled = cycleState.remindersEnabled,
                    discreetReminders = cycleState.discreetReminders,
                    pinEnabled = cycleState.pinEnabled,
                    requiresInitialSetup = !cycleState.initialSetupComplete,
                    setupError = cycleState.error,
                    onSetUpTracking = { start, end, cycleLength, bleedingDays ->
                        cycleViewModel.setUpTracking(start, end, cycleLength, bleedingDays)
                    },
                    onClearSetupError = { cycleViewModel.clearError() },
                    onLogPeriodStart = { date -> cycleViewModel.logPeriodStart(date) },
                    onLogPeriodEnd = { date -> cycleViewModel.logPeriodEnd(date) },
                    onSetFlow = { cycleViewModel.setFlowLevel(it) },
                    onLogSymptom = { type, intensity, custom ->
                        moodViewModel.logSymptom(type, intensity, custom)
                    },
                    onOpenLog = { selectedTab = 1 },
                    onRemindersChange = { enabled, discreet ->
                        cycleViewModel.setReminderPreferences(enabled, discreet)
                    },
                    onSetPin = { cycleViewModel.setCyclePin(it) },
                    onClearPin = { cycleViewModel.clearCyclePin() }
                )
                1 -> LogTab(
                    hasCycle = cycleState.cycles.isNotEmpty(),
                    inPmsWindow = cycleState.inPmsWindow,
                    onLogMood = { type, notes, sleep, stress ->
                        moodViewModel.logMood(type, notes, sleep, stress)
                    },
                    onLogSymptom = { type, intensity, custom ->
                        moodViewModel.logSymptom(type, intensity, custom)
                    }
                )
                2 -> HistoryTab(
                    recentMoods = recentMoods,
                    recentSymptoms = recentSymptoms,
                    cycleHistory = cycleState.cycles,
                    insight = cycleState.insight,
                    onDeleteMood = { moodViewModel.deleteMood(it) },
                    onDeleteSymptom = { moodViewModel.deleteSymptom(it) },
                    onDeletePeriod = { cycleViewModel.deletePeriod(it) },
                    onUpdatePeriod = { cycle, start, end ->
                        cycleViewModel.updatePeriod(cycle, start, end)
                    }
                )
            }
            }
        }
    }
}

/**
 * Dashboard overview. Setup stays compact so logging stays reachable.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardTab(
    cycleDisplay: com.example.myloveapp.data.models.CycleDisplay?,
    predictedMood: Pair<MoodType, Double>?,
    dailyMessage: String?,
    mlConfidence: String,
    avgCycleLength: Int?,
    typicalBleedingDays: Int?,
    cycles: List<Cycle>,
    fertile: FertileEstimate?,
    inPmsWindow: Boolean,
    suggestions: List<String>,
    insightSummary: String?,
    recentMoods: List<com.example.myloveapp.data.models.Mood>,
    recentSymptoms: List<com.example.myloveapp.data.models.Symptom>,
    remindersEnabled: Boolean,
    discreetReminders: Boolean,
    pinEnabled: Boolean,
    requiresInitialSetup: Boolean,
    setupError: String?,
    onSetUpTracking: (Long, Long?, Int, Int) -> Unit,
    onClearSetupError: () -> Unit,
    onLogPeriodStart: (Long) -> Unit,
    onLogPeriodEnd: (Long) -> Unit,
    onSetFlow: (Int) -> Unit,
    onLogSymptom: (SymptomType, Int, String?) -> Unit,
    onOpenLog: () -> Unit,
    onRemindersChange: (Boolean, Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit
) {
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var showSetupDialog by remember { mutableStateOf(false) }
    LaunchedEffect(requiresInitialSetup) {
        if (!requiresInitialSetup) showSetupDialog = false
    }
    val todayPickerMillis = remember {
        com.example.myloveapp.services.localDateToUtcDateMillis(
            LocalDate.now(ZoneId.systemDefault())
        )
    }
    val startDatePickerState = rememberDatePickerState(initialSelectedDateMillis = todayPickerMillis)
    val endDatePickerState = rememberDatePickerState(initialSelectedDateMillis = todayPickerMillis)

    if (showSetupDialog) {
        CycleSetupDialog(
            errorMessage = setupError,
            onDismiss = { showSetupDialog = false },
            onSave = { start, end, cycleLength, bleedingDays ->
                onSetUpTracking(start, end, cycleLength, bleedingDays)
            }
        )
    }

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
        ) { DatePicker(state = startDatePickerState) }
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
                    },
                    modifier = Modifier.testTag("period-end-confirm")
                ) { Text("Save end date") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) { DatePicker(state = endDatePickerState) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (cycleDisplay != null) {
            Text(
                "Day ${cycleDisplay.currentDay} of cycle",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("cycle-day-label")
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
        LazyColumn(
            modifier = Modifier.weight(1f).testTag("cycle-dashboard-list"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
        if (requiresInitialSetup) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = trackerCardColors()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Start with your cycle", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(
                            "Add the first day of your most recent period and your usual cycle lengths. " +
                                "Your dates stay on this device.",
                            fontSize = 13.sp,
                            color = trackerMuted()
                        )
                        Button(
                            onClick = {
                                onClearSetupError()
                                showSetupDialog = true
                            },
                            colors = trackerButtonColors(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Set up tracking") }
                    }
                }
            }
        }

        item {
            dailyMessage?.let { message ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = trackerCardColors()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Today", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(message, fontSize = 14.sp)
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = trackerCardColors()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Cycle", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    if (cycleDisplay != null) {
                        cycleDisplay.phase?.let { phase ->
                            Text("Estimated phase: ${phase.getDisplayName()}", fontSize = 14.sp)
                            Text(phase.getDescription(), fontSize = 12.sp, color = trackerMuted())
                        } ?: Text(
                            when {
                                cycleDisplay.isEstimatedPeriodOverdue ->
                                    "Your estimated period date has passed. Cycle timing can vary; log a new start when your period begins."
                                cycleDisplay.nextPeriodPrediction != null ->
                                    "Your next-period estimate is today. Calendar estimates can vary."
                                else ->
                                    "Phase estimate needs your usual period and cycle lengths."
                            },
                            fontSize = 13.sp,
                            color = trackerMuted()
                        )
                        cycleDisplay.nextPeriodPrediction?.let { nextPeriod ->
                            val daysUntil = ChronoUnit.DAYS.between(
                                LocalDate.now(ZoneId.systemDefault()),
                                Instant.ofEpochMilli(nextPeriod).atZone(ZoneOffset.UTC).toLocalDate()
                            )
                            Text(
                                if (cycleDisplay.isEstimatedPeriodOverdue) {
                                    "Expected start date has passed: ${formatDate(nextPeriod)}"
                                } else {
                                    "Estimated next period: ${formatDate(nextPeriod)}"
                                },
                                fontSize = 14.sp
                            )
                            if (!cycleDisplay.isEstimatedPeriodOverdue && daysUntil > 0) {
                                Text(
                                    "About $daysUntil days until that estimate.",
                                    fontSize = 13.sp,
                                    color = trackerMuted()
                                )
                            }
                            Text(
                                "This date is based on your cycle history and may vary.",
                                fontSize = 12.sp,
                                color = trackerMuted()
                            )
                        } ?: Text(
                            "Add another period start or your usual cycle length to estimate the next date.",
                            fontSize = 12.sp,
                            color = trackerMuted()
                        )
                        fertile?.let { estimate ->
                            val dayFormat = DateTimeFormatter.ofPattern("MMM dd")
                            Text(
                                "Estimated ovulation: ${estimate.ovulation.format(dayFormat)}",
                                fontSize = 14.sp
                            )
                            Text(
                                "Estimated fertile window: ${estimate.windowStart.format(dayFormat)} – ${estimate.windowEnd.format(dayFormat)}. A calendar cannot confirm ovulation.",
                                fontSize = 12.sp,
                                color = trackerMuted()
                            )
                        }
                        insightSummary?.let { summary ->
                            Text(summary, fontSize = 12.sp, color = trackerMuted())
                        }
                        if (inPmsWindow) {
                            Text(
                                "You are in the estimated week before a period. Logging mood and body changes here is the PMS record.",
                                fontSize = 12.sp,
                                color = trackerMuted()
                            )
                        }
                        val flowLabel = when (cycleDisplay.cycle.flowLevel) {
                            1 -> "Light"
                            2 -> "Medium"
                            3 -> "Heavy"
                            else -> null
                        }
                        if (flowLabel != null) {
                            Text("Recorded flow: $flowLabel", fontSize = 13.sp)
                        }
                    } else {
                        Text(
                            "Log your most recent period to begin tracking.",
                            fontSize = 14.sp,
                            color = trackerMuted()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                startDatePickerState.selectedDateMillis = todayPickerMillis
                                showStartDatePicker = true
                            },
                            enabled = cycleDisplay == null || cycleDisplay.cycle.endDate != null,
                            colors = trackerButtonColors(),
                            modifier = Modifier.weight(1f)
                        ) { Text("Start Period") }
                        if (cycleDisplay != null && cycleDisplay.cycle.endDate == null) {
                            OutlinedButton(
                                onClick = {
                                    endDatePickerState.selectedDateMillis = todayPickerMillis
                                    showEndDatePicker = true
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = trackerInk()),
                                modifier = Modifier.weight(1f)
                            ) { Text("End Period") }
                        }
                    }
                    if (cycleDisplay != null && cycleDisplay.cycle.endDate == null) {
                        Text("Flow on this period", fontSize = 12.sp, color = trackerMuted())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = cycleDisplay.cycle.flowLevel == 1,
                                onClick = { onSetFlow(1) },
                                label = { Text("Light") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = cycleDisplay.cycle.flowLevel == 2,
                                onClick = { onSetFlow(2) },
                                label = { Text("Medium") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = cycleDisplay.cycle.flowLevel == 3,
                                onClick = { onSetFlow(3) },
                                label = { Text("Heavy") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        FilterChip(
                            selected = false,
                            onClick = { onLogSymptom(SymptomType.SPOTTING, 1, null) },
                            label = { Text("Spotting") }
                        )
                    }
                }
            }
        }

        item {
            val todayStamp = com.example.myloveapp.services.localDateToUtcDateMillis(
                LocalDate.now(ZoneId.systemDefault())
            )
            val todayMoods = recentMoods.filter { it.date == todayStamp }
            val todaySymptoms = recentSymptoms.filter { it.date == todayStamp }
            Card(modifier = Modifier.fillMaxWidth(), colors = trackerCardColors()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Logged today", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    if (todayMoods.isEmpty() && todaySymptoms.isEmpty()) {
                        Text(
                            "Mood, symptoms, energy and sleep are recorded on Log. Nothing is saved for today yet.",
                            fontSize = 13.sp,
                            color = trackerMuted()
                        )
                    } else {
                        todayMoods.forEach { mood ->
                            Text("Mood: ${mood.moodType.displayName}", fontSize = 13.sp)
                        }
                        todaySymptoms.forEach { symptom ->
                            Text(
                                "${symptomLabel(symptom)} · ${symptom.intensity}/5",
                                fontSize = 13.sp
                            )
                        }
                    }
                    TextButton(onClick = onOpenLog) { Text("Log symptoms and mood") }
                }
            }
        }

        item {
            predictedMood?.let { (mood, confidence) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = trackerCardColors()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Mood pattern estimate", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(
                            "Most common estimate: ${mood.displayName}",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text("Pattern match: ${(confidence * 100).toInt()}%", fontSize = 13.sp, color = trackerMuted())
                        Text(mlConfidence, fontSize = 12.sp, color = trackerMuted())
                    }
                }
            }
        }

        item {
            val completedLengths = cycles.mapNotNull { cycle ->
                val end = cycle.endDate ?: return@mapNotNull null
                val days = ChronoUnit.DAYS.between(
                    Instant.ofEpochMilli(cycle.startDate).atZone(ZoneOffset.UTC).toLocalDate(),
                    Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate()
                ) + 1
                days.takeIf { it in 1..15 }
            }
            Card(modifier = Modifier.fillMaxWidth(), colors = trackerCardColors()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("From your records", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        avgCycleLength?.let { "Typical cycle length: $it days" }
                            ?: "Typical cycle length: add your usual length or log more periods",
                        fontSize = 14.sp
                    )
                    typicalBleedingDays?.let {
                        Text("Usual period length: $it days", fontSize = 14.sp)
                    }
                    if (completedLengths.isNotEmpty()) {
                        val average = completedLengths.average()
                        Text(
                            "Average recorded period: ${"%.1f".format(average)} days across ${completedLengths.size}.",
                            fontSize = 13.sp,
                            color = trackerMuted()
                        )
                    }
                }
            }
        }

        item {
            CycleMonthCalendar(
                cycles = cycles,
                cycleLength = avgCycleLength,
                bleedingDays = typicalBleedingDays
            )
        }

        if (suggestions.isNotEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), colors = trackerCardColors()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Care notes", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        suggestions.forEach { note -> Text(note, fontSize = 13.sp) }
                    }
                }
            }
        }

        item {
            CycleReminderCard(
                remindersEnabled = remindersEnabled,
                discreetReminders = discreetReminders,
                pinEnabled = pinEnabled,
                onRemindersChange = onRemindersChange,
                onSetPin = onSetPin,
                onClearPin = onClearPin
            )
        }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CycleSetupDialog(
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (Long, Long?, Int, Int) -> Unit
) {
    val today = remember { LocalDate.now(ZoneId.systemDefault()) }
    val todayMillis = remember {
        com.example.myloveapp.services.localDateToUtcDateMillis(today)
    }
    val selectableDates = remember(todayMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val selected = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return !selected.isAfter(today)
            }
            override fun isSelectableYear(year: Int): Boolean = year <= today.year
        }
    }
    val yearRange = remember(today) { (today.year - 1)..today.year }
    val startPickerState = rememberDatePickerState(
        initialDisplayedMonthMillis = todayMillis,
        yearRange = yearRange,
        selectableDates = selectableDates
    )
    val endPickerState = rememberDatePickerState(
        initialDisplayedMonthMillis = todayMillis,
        yearRange = yearRange,
        selectableDates = selectableDates
    )
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }
    var cycleLengthText by remember { mutableStateOf("") }
    var bleedingDaysText by remember { mutableStateOf("") }
    var periodHasEnded by remember { mutableStateOf<Boolean?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current

    val cycleLength = cycleLengthText.toIntOrNull()
    val bleedingDays = bleedingDaysText.toIntOrNull()
    val canSave = startPickerState.selectedDateMillis != null &&
        cycleLength != null && cycleLength in 10..90 &&
        bleedingDays != null && bleedingDays in 1..15 &&
        periodHasEnded != null &&
        (periodHasEnded != true || endPickerState.selectedDateMillis != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("cycle-setup-dialog"),
        title = { Text("Set up cycle tracking") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Use the first day of your most recent period and your usual cycle lengths.")
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 13.sp,
                        modifier = Modifier.testTag("cycle-setup-error")
                    )
                }
                OutlinedButton(
                    onClick = { showStartPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        startPickerState.selectedDateMillis?.let { "Period started: ${formatPickerDate(it)}" }
                            ?: "Choose period start date"
                    )
                }
                if (showStartPicker) {
                    DatePicker(
                        state = startPickerState,
                        showModeToggle = false,
                        title = null,
                        headline = null,
                        modifier = Modifier.height(360.dp)
                    )
                    TextButton(
                        enabled = startPickerState.selectedDateMillis != null,
                        onClick = { showStartPicker = false },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Choose date") }
                }
                OutlinedTextField(
                    value = cycleLengthText,
                    onValueChange = { cycleLengthText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Usual cycle length (10–90 days)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup-cycle-length")
                )
                OutlinedTextField(
                    value = bleedingDaysText,
                    onValueChange = { bleedingDaysText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Usual period length (1–15 days)") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("setup-period-length")
                )
                Text("Has the most recent period ended?")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = periodHasEnded == true,
                        onClick = {
                            periodHasEnded = true
                            keyboard?.hide()
                        },
                        label = { Text("Yes, it ended") }
                    )
                    FilterChip(
                        selected = periodHasEnded == false,
                        onClick = {
                            periodHasEnded = false
                            keyboard?.hide()
                        },
                        label = { Text("Still ongoing") }
                    )
                }
                if (periodHasEnded == true) {
                    OutlinedButton(
                        onClick = { showEndPicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            endPickerState.selectedDateMillis?.let { "Period ended: ${formatPickerDate(it)}" }
                                ?: "Choose period end date"
                        )
                    }
                    if (showEndPicker) {
                        DatePicker(
                            state = endPickerState,
                            showModeToggle = false,
                            title = null,
                            headline = null,
                            modifier = Modifier.height(360.dp)
                        )
                        TextButton(
                            enabled = endPickerState.selectedDateMillis != null,
                            onClick = { showEndPicker = false },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Choose date") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                modifier = Modifier.testTag("cycle-setup-save"),
                enabled = canSave,
                onClick = {
                    keyboard?.hide()
                    val start = startPickerState.selectedDateMillis ?: return@TextButton
                    val length = cycleLength ?: return@TextButton
                    val bleeding = bleedingDays ?: return@TextButton
                    android.util.Log.i(
                        "CycleSetup",
                        "confirm clicked start=$start end=${endPickerState.selectedDateMillis} length=$length bleeding=$bleeding ended=$periodHasEnded"
                    )
                    onSave(start, if (periodHasEnded == true) endPickerState.selectedDateMillis else null, length, bleeding)
                }
            ) { Text("Save starting data") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * Log tab for entering moods and symptoms
 */
@Composable
fun LogTab(
    hasCycle: Boolean,
    inPmsWindow: Boolean,
    onLogMood: (MoodType, String, Float?, Int?) -> Unit,
    onLogSymptom: (SymptomType, Int, String?) -> Unit
) {
    var selectedMood by remember { mutableStateOf<MoodType?>(null) }
    var notes by remember { mutableStateOf("") }
    var sleepHours by remember { mutableStateOf("") }
    var sleepQuality by remember { mutableStateOf<Int?>(null) }
    var stressLevel by remember { mutableStateOf("") }
    var energy by remember { mutableStateOf(3) }
    var selectedSymptoms by remember { mutableStateOf(setOf<SymptomType>()) }
    var customSymptom by remember { mutableStateOf("") }
    var intensity by remember { mutableStateOf(3) }
    val parsedSleepHours = sleepHours.replace(',', '.').toFloatOrNull()
    val parsedStressLevel = stressLevel.toIntOrNull()
    val invalidSleepHours = sleepHours.isNotBlank() &&
        (parsedSleepHours == null || !parsedSleepHours.isFinite() || parsedSleepHours !in 0f..24f)
    val invalidStressLevel = stressLevel.isNotBlank() &&
        (parsedStressLevel == null || parsedStressLevel !in 1..5)

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("cycle-log-list"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!hasCycle) {
            item {
                Text(
                    "Set up tracking or record a period start before logging mood and symptoms.",
                    color = Color.Gray
                )
            }
        }
        if (inPmsWindow) {
            item {
                Text(
                    "Estimated PMS window. Symptoms you log today are included in the pre-period record.",
                    color = Color.Gray,
                    fontSize = 13.sp
                )
            }
        }

        item {
            Text(
                text = "Mood",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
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
                            modifier = Modifier.weight(1f).testTag("mood-${mood.name}")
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
                    label = { Text("Sleep hours (0–24)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = invalidSleepHours,
                    supportingText = { if (invalidSleepHours) Text("Enter a value from 0 to 24.") },
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = stressLevel,
                    onValueChange = { stressLevel = it.filter(Char::isDigit).take(1) },
                    label = { Text("Stress (1–5)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = invalidStressLevel,
                    supportingText = { if (invalidStressLevel) Text("Enter 1 to 5.") },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Text("Sleep quality", fontSize = 14.sp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                (1..5).forEach { level ->
                    FilterChip(
                        selected = sleepQuality == level,
                        onClick = { sleepQuality = if (sleepQuality == level) null else level },
                        label = { Text("$level") }
                    )
                }
            }
            Text("1 is poor, 5 is rested. Saved with today's mood.", fontSize = 12.sp, color = trackerMuted())
        }
        
        item {
            Button(
                onClick = {
                    selectedMood?.let { mood ->
                        val savedNotes = buildString {
                            append(notes.trim())
                            sleepQuality?.let { quality ->
                                if (isNotEmpty()) append('\n')
                                append("Sleep quality: $quality/5")
                            }
                        }
                        onLogMood(
                            mood,
                            savedNotes,
                            if (sleepHours.isBlank()) null else parsedSleepHours,
                            if (stressLevel.isBlank()) null else parsedStressLevel
                        )
                        notes = ""
                        sleepHours = ""
                        stressLevel = ""
                        sleepQuality = null
                        selectedMood = null
                    }
                },
                enabled = hasCycle && selectedMood != null && !invalidSleepHours && !invalidStressLevel,
                colors = trackerButtonColors(),
                modifier = Modifier.fillMaxWidth().testTag("log-mood-submit")
            ) {
                Text("Log Mood")
            }
        }

        item {
            Text("Energy", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
            Text("Level $energy of 5. This is what you record, not a diagnosis.", fontSize = 12.sp, color = trackerMuted())
            Slider(
                value = energy.toFloat(),
                onValueChange = { energy = it.toInt().coerceIn(1, 5) },
                valueRange = 1f..5f,
                steps = 3
            )
            OutlinedButton(
                onClick = { onLogSymptom(SymptomType.ENERGY, energy, null) },
                enabled = hasCycle,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = trackerInk()),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save energy") }
        }
        
        item {
            HorizontalDivider()
        }
        
        item {
            Text(
                text = "Symptoms",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
            Text("Select every symptom that applies today.", fontSize = 13.sp, color = trackerMuted())
        }
        
        items(
            items = SymptomType.entries.filter { it != SymptomType.ENERGY }.chunked(2),
            key = { row -> row.joinToString("-") { it.name } }
        ) { symptomRow ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                symptomRow.forEach { symptom ->
                    FilterChip(
                        selected = symptom in selectedSymptoms,
                        onClick = {
                            selectedSymptoms = if (symptom in selectedSymptoms) {
                                selectedSymptoms - symptom
                            } else {
                                selectedSymptoms + symptom
                            }
                        },
                        label = { Text(symptom.displayName, fontSize = 12.sp) },
                        modifier = Modifier.weight(1f).testTag("symptom-${symptom.name}")
                    )
                }
                if (symptomRow.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
        
        item {
            if (SymptomType.OTHER in selectedSymptoms) {
                OutlinedTextField(
                    value = customSymptom,
                    onValueChange = { customSymptom = it.take(40) },
                    label = { Text("Name this symptom") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
            Text("Severity: $intensity", fontSize = 14.sp)
            Text("1 is mild, 5 is strong. The same rating is saved for each selected symptom.", fontSize = 12.sp, color = trackerMuted())
            Slider(
                value = intensity.toFloat(),
                onValueChange = { intensity = it.toInt().coerceIn(1, 5) },
                valueRange = 1f..5f,
                steps = 3
            )
        }
        
        item {
            val otherNeedsName = SymptomType.OTHER in selectedSymptoms && customSymptom.isBlank()
            Button(
                onClick = {
                    selectedSymptoms.forEach { symptom ->
                        onLogSymptom(
                            symptom,
                            intensity,
                            if (symptom == SymptomType.OTHER) customSymptom else null
                        )
                    }
                    selectedSymptoms = emptySet()
                    customSymptom = ""
                    intensity = 3
                },
                enabled = hasCycle && selectedSymptoms.isNotEmpty() && !otherNeedsName,
                colors = trackerButtonColors(),
                modifier = Modifier.fillMaxWidth().testTag("log-symptom-submit")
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
    cycleHistory: List<Cycle>,
    insight: CycleInsight?,
    onDeleteMood: (com.example.myloveapp.data.models.Mood) -> Unit,
    onDeleteSymptom: (com.example.myloveapp.data.models.Symptom) -> Unit,
    onDeletePeriod: (Cycle) -> Unit,
    onUpdatePeriod: (Cycle, Long, Long?) -> Unit
) {
    var editingPeriod by remember { mutableStateOf<Cycle?>(null) }
    var periodPendingRemoval by remember { mutableStateOf<Cycle?>(null) }
    var selectedDate by remember { mutableStateOf<Long?>(null) }
    val recordedDates = (recentMoods.map { it.date } + recentSymptoms.map { it.date } + cycleHistory.map { it.startDate })
        .distinct()
        .sortedDescending()
    val selectedDay = selectedDate
    val visibleMoods = if (selectedDay == null) recentMoods else recentMoods.filter { it.date == selectedDay }
    val visibleSymptoms = if (selectedDay == null) recentSymptoms else recentSymptoms.filter { it.date == selectedDay }
    val visibleCycles = if (selectedDay == null) {
        cycleHistory
    } else {
        cycleHistory.filter { cycle ->
            val end = cycle.endDate ?: cycle.startDate
            selectedDay in cycle.startDate..end
        }
    }
    editingPeriod?.let { cycle ->
        PeriodEditDialog(
            cycle = cycle,
            onDismiss = { editingPeriod = null },
            onSave = { start, end ->
                onUpdatePeriod(cycle, start, end)
                editingPeriod = null
            }
        )
    }
    periodPendingRemoval?.let { cycle ->
        AlertDialog(
            onDismissRequest = { periodPendingRemoval = null },
            title = { Text("Remove this period?") },
            text = { Text("This also removes mood and symptom logs saved on that period. It stays on this device until you confirm.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeletePeriod(cycle)
                    periodPendingRemoval = null
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { periodPendingRemoval = null }) { Text("Cancel") }
            }
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("cycle-history-list"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            insight?.let { CycleInsightCard(it) }
        }
        if (recordedDates.isNotEmpty()) {
            item {
                Text("Look up a day", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(
                    "Estimates stay on the dashboard. This list is only what was saved.",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedDate == null,
                            onClick = { selectedDate = null },
                            label = { Text("All") }
                        )
                    }
                    items(recordedDates, key = { "history-date-$it" }) { date ->
                        FilterChip(
                            selected = selectedDate == date,
                            onClick = { selectedDate = date },
                            label = { Text(formatDate(date)) }
                        )
                    }
                }
            }
        }
        item {
            Text("Recent Moods", fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        if (visibleMoods.isEmpty()) {
            item {
                Text(
                    "No moods logged yet.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    modifier = Modifier.testTag("history-no-moods")
                )
            }
        }

        items(visibleMoods, key = { "mood-${it.id}" }) { mood ->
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
                    TextButton(
                        onClick = { onDeleteMood(mood) },
                        modifier = Modifier.testTag("history-delete-mood")
                    ) {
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
        
        if (visibleSymptoms.isEmpty()) {
            item {
                Text(
                    "No symptoms logged yet.",
                    fontSize = 14.sp,
                    color = Color.Gray,
                    modifier = Modifier.testTag("history-no-symptoms")
                )
            }
        }

        items(visibleSymptoms, key = { "symptom-${it.id}" }) { symptom ->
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
                            text = symptomLabel(symptom),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("history-symptom")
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
                    TextButton(
                        onClick = { onDeleteSymptom(symptom) },
                        modifier = Modifier.testTag("history-delete-symptom")
                    ) {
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

        if (visibleCycles.isEmpty()) {
            item {
                Text(
                    text = "No period history has been recorded yet.",
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }
        } else {
            items(visibleCycles, key = { "cycle_history_${it.id}" }) { cycle ->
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
                        cycle.endDate?.let { end ->
                            Text(
                                text = "Period ended: ${formatDate(end)}",
                                fontSize = 13.sp
                            )
                            val days = ChronoUnit.DAYS.between(
                                Instant.ofEpochMilli(cycle.startDate).atZone(ZoneOffset.UTC).toLocalDate(),
                                Instant.ofEpochMilli(end).atZone(ZoneOffset.UTC).toLocalDate()
                            ) + 1
                            Text(text = "Period length: $days days", fontSize = 13.sp)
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
                        }
                        val flowLabel = when (cycle.flowLevel) {
                            1 -> "Light"
                            2 -> "Medium"
                            3 -> "Heavy"
                            else -> "Not recorded"
                        }
                        Text(text = "Flow: $flowLabel", fontSize = 13.sp)
                        if (cycle.legacyMenstrualId != null) {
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editingPeriod = cycle }) { Text("Correct dates") }
                            TextButton(onClick = { periodPendingRemoval = cycle }) { Text("Remove") }
                        }
                    }
                }
            }
        }

        item {
            CycleEducationCard()
        }
    }
}

/**
 * Helper function to format date
 */
@Composable
private fun trackerCardColors(): CardColors {
    val dark = isSystemInDarkTheme()
    return CardDefaults.cardColors(
        containerColor = if (dark) Color(0xFF2C2C30) else Color(0xFFF4F2F6),
        contentColor = if (dark) Color(0xFFF3F0F4) else Color(0xFF1C1B1F)
    )
}

@Composable
private fun trackerInk(): Color =
    if (isSystemInDarkTheme()) Color(0xFFF3F0F4) else Color(0xFF1C1B1F)

@Composable
private fun trackerMuted(): Color =
    if (isSystemInDarkTheme()) Color(0xFFC8C4CE) else Color(0xFF4A4450)

@Composable
private fun trackerButtonColors(): ButtonColors {
    val dark = isSystemInDarkTheme()
    return ButtonDefaults.buttonColors(
        containerColor = if (dark) Color(0xFFE7D3B0) else Color(0xFF5C4A32),
        contentColor = if (dark) Color(0xFF2A2118) else Color(0xFFFFFBF7)
    )
}

private fun formatPickerDate(timestamp: Long): String {
    val localDate = Instant.ofEpochMilli(timestamp).atZone(ZoneOffset.UTC).toLocalDate()
    return localDate.format(DateTimeFormatter.ofPattern("MMM dd, yyyy", java.util.Locale.getDefault()))
}

private fun formatDate(timestamp: Long): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneOffset.UTC).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("MMM dd, yyyy", java.util.Locale.getDefault()))
}

@Composable
private fun CycleReminderCard(
    remindersEnabled: Boolean,
    discreetReminders: Boolean,
    pinEnabled: Boolean,
    onRemindersChange: (Boolean, Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onClearPin: () -> Unit
) {
    var pin by remember { mutableStateOf("") }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Privacy and reminders", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Records stay in this app's private storage. The PIN only hides these screens. It does not encrypt the saved periods, moods, or symptoms.",
                fontSize = 13.sp,
                color = Color.Gray
            )
            Text(
                "Reminders are scheduled only while Android notifications are allowed. A time-zone or clock change recalculates them. Discreet text avoids cycle words on the lock screen.",
                fontSize = 13.sp,
                color = Color.Gray
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Period and log reminders", modifier = Modifier.weight(1f))
                Switch(checked = remindersEnabled, onCheckedChange = { onRemindersChange(it, discreetReminders) })
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Discreet notification text", modifier = Modifier.weight(1f))
                Switch(
                    checked = discreetReminders,
                    onCheckedChange = { onRemindersChange(remindersEnabled, it) },
                    enabled = remindersEnabled
                )
            }
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter(Char::isDigit).take(6) },
                label = { Text(if (pinEnabled) "Replace PIN" else "Set a 4–6 digit PIN") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onSetPin(pin); pin = "" }, enabled = pin.length >= 4) { Text("Save PIN") }
                if (pinEnabled) {
                    TextButton(onClick = onClearPin) { Text("Remove PIN") }
                }
            }
        }
    }
}

@Composable
private fun CyclePinGate(error: String?, onUnlock: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("This PIN only hides the cycle screens. It does not encrypt saved records.", fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter(Char::isDigit).take(6) },
            label = { Text("PIN") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            visualTransformation = PasswordVisualTransformation(),
            isError = error != null
        )
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = { onUnlock(pin) }, enabled = pin.length >= 4) { Text("Unlock") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodEditDialog(
    cycle: Cycle,
    onDismiss: () -> Unit,
    onSave: (Long, Long?) -> Unit
) {
    val startState = rememberDatePickerState(initialSelectedDateMillis = cycle.startDate)
    val endState = rememberDatePickerState(initialSelectedDateMillis = cycle.endDate ?: cycle.startDate)
    var ended by remember { mutableStateOf(cycle.endDate != null) }
    var showStart by remember { mutableStateOf(false) }
    var showEnd by remember { mutableStateOf(false) }
    if (showStart) {
        DatePickerDialog(
            onDismissRequest = { showStart = false },
            confirmButton = { TextButton(onClick = { showStart = false }) { Text("OK") } }
        ) { DatePicker(state = startState) }
    }
    if (showEnd) {
        DatePickerDialog(
            onDismissRequest = { showEnd = false },
            confirmButton = { TextButton(onClick = { showEnd = false }) { Text("OK") } }
        ) { DatePicker(state = endState) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct period dates") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showStart = true }) {
                    Text("Start: ${startState.selectedDateMillis?.let(::formatDate) ?: "Choose"}")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Period has ended", modifier = Modifier.weight(1f))
                    Switch(checked = ended, onCheckedChange = { ended = it })
                }
                if (ended) {
                    TextButton(onClick = { showEnd = true }) {
                        Text("End: ${endState.selectedDateMillis?.let(::formatDate) ?: "Choose"}")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = startState.selectedDateMillis != null && (!ended || endState.selectedDateMillis != null),
                onClick = {
                    val start = startState.selectedDateMillis ?: return@TextButton
                    onSave(start, if (ended) endState.selectedDateMillis else null)
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

