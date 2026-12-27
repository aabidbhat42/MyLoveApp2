package com.example.myloveapp.ui.cycle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CycleDisplay
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.repository.CycleRepository
import com.example.myloveapp.services.CycleTrackerService
import com.example.myloveapp.services.MessageGeneratorService
import com.example.myloveapp.services.MoodPredictionService
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.services.CycleCareScheduler
import com.example.myloveapp.services.CycleInsight
import com.example.myloveapp.services.FertileEstimate
import com.example.myloveapp.services.buildCycleInsight
import com.example.myloveapp.services.estimateOvulation
import com.example.myloveapp.services.findOverlappingPeriod
import com.example.myloveapp.services.isInPmsWindow
import com.example.myloveapp.services.datePickerMillisToUtcDateMillis
import com.example.myloveapp.services.localDateToUtcDateMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import android.util.Log

private const val SETUP_LOG = "CycleSetup"

class CycleTrackerViewModel(
    private val repository: CycleRepository,
    private val cycleTrackerService: CycleTrackerService,
    private val moodPredictionService: MoodPredictionService,
    private val messageGenerator: MessageGeneratorService,
    private val profileRepository: CycleProfileRepository
) : ViewModel() {
    private val careScheduler = CycleCareScheduler(profileRepository.applicationContext())
    private var latestMoods: List<com.example.myloveapp.data.models.Mood> = emptyList()
    private var latestSymptoms: List<Symptom> = emptyList()
    private var lastScheduleKey: String? = null
    private val initialProfile = profileRepository.getProfile()
    private val _uiState = MutableStateFlow(
        CycleTrackerUiState(
            avgCycleLength = initialProfile.typicalCycleLength,
            typicalBleedingDays = initialProfile.typicalBleedingDays,
            initialSetupComplete = initialProfile.setupComplete,
            remindersEnabled = initialProfile.remindersEnabled,
            discreetReminders = initialProfile.discreetReminders,
            pinEnabled = initialProfile.pinEnabled
        )
    )
    val uiState: StateFlow<CycleTrackerUiState> = _uiState.asStateFlow()

    private val _currentCycleDisplay = MutableStateFlow<CycleDisplay?>(null)
    val currentCycleDisplay: StateFlow<CycleDisplay?> = _currentCycleDisplay.asStateFlow()
    private val _predictedMood = MutableStateFlow<Pair<MoodType, Double>?>(null)
    val predictedMood: StateFlow<Pair<MoodType, Double>?> = _predictedMood.asStateFlow()
    private val _dailyMessage = MutableStateFlow<String?>(null)
    val dailyMessage: StateFlow<String?> = _dailyMessage.asStateFlow()
    private var lastMessageCycleDay: Triple<Long, Int, com.example.myloveapp.data.models.CyclePhase?>? = null

    init {
        observeCycles()
    }

    private fun observeCycles() {
        viewModelScope.launch {
            repository.getAllCycles()
                .combine(repository.getAllMoods()) { cycles, moods -> cycles to moods }
                .combine(repository.getAllSymptoms()) { cycleMoods, symptoms ->
                    Triple(cycleMoods.first, cycleMoods.second, symptoms)
                }
                .collect { (cycles, moods, symptoms) ->
                    latestMoods = moods
                    latestSymptoms = symptoms
                    updateFromCycles(cycles)
                    trainModel(cycles, moods)
                }
        }
        viewModelScope.launch {
            flow {
                while (true) {
                    emit(Unit)
                    delay(60_000)
                }
            }.collect {
                updateFromCycles(_uiState.value.cycles)
            }
        }
    }

    private fun updateFromCycles(cycles: List<Cycle>) {
        val profile = profileRepository.getProfile()
        val cycleLength = cycleTrackerService.estimateCycleLength(cycles, profile.typicalCycleLength)
        val currentCycle = cycles.maxByOrNull { it.startDate }
        val actualBleedingDays = currentCycle?.let(cycleTrackerService::getRecordedBleedingDays)
        val bleedingDays = actualBleedingDays ?: profile.typicalBleedingDays
        val fertile = currentCycle?.let {
            cycleTrackerService.estimateOvulation(it.startDate, cycleLength, bleedingDays)
        }
        val today = LocalDate.now(ZoneId.systemDefault())
        val inPmsWindow = currentCycle?.let {
            cycleTrackerService.isInPmsWindow(it.startDate, cycleLength, today)
        } == true
        val insight = buildCycleInsight(
            cycleTrackerService,
            cycles,
            latestMoods,
            latestSymptoms,
            profile.typicalCycleLength,
            profile.typicalBleedingDays
        )

        _uiState.value = _uiState.value.copy(
            cycles = cycles,
            avgCycleLength = cycleLength,
            typicalBleedingDays = bleedingDays,
            initialSetupComplete = profile.setupComplete,
            fertile = fertile,
            inPmsWindow = inPmsWindow,
            insight = insight,
            remindersEnabled = profile.remindersEnabled,
            discreetReminders = profile.discreetReminders,
            pinEnabled = profile.pinEnabled
        )
        val display = currentCycle?.let {
            cycleTrackerService.getCycleDisplay(it, cycleLength, bleedingDays)
        }
        _currentCycleDisplay.value = display
        _predictedMood.value = display?.let {
            if (it.phase == null) null else moodPredictionService.predictMood(
                cycleDay = it.currentDay,
                cycleLength = cycleLength,
                bleedingDays = bleedingDays
            )
        }

        if (display?.phase != null) {
            val messageKey = Triple(display.cycle.id, display.currentDay, display.phase)
            if (lastMessageCycleDay != messageKey) {
                lastMessageCycleDay = messageKey
                generateDailyMessage(display)
            }
        } else {
            lastMessageCycleDay = null
            _dailyMessage.value = null
        }
        val nextPeriod = _currentCycleDisplay.value?.nextPeriodPrediction?.let(cycleTrackerService::utcCalendarDate)
        val allowed = careScheduler.notificationsAllowed()
        val scheduleKey = "${profile.remindersEnabled}|${profile.discreetReminders}|$nextPeriod|$inPmsWindow|$allowed"
        if (scheduleKey != lastScheduleKey) {
            lastScheduleKey = scheduleKey
            // WorkManager and notification IPC must not run on the main thread. The
            // instrumented scheduler uses a test executor, and a blocking call here leaves
            // Compose stuck in setContent.
            viewModelScope.launch(Dispatchers.IO) {
                careScheduler.reschedule(
                    enabled = profile.remindersEnabled,
                    discreet = profile.discreetReminders,
                    nextPeriod = nextPeriod,
                    inPmsWindow = inPmsWindow
                )
            }
        }
    }

    fun setReminderPreferences(enabled: Boolean, discreet: Boolean) {
        profileRepository.setReminders(enabled, discreet)
        lastScheduleKey = null
        updateFromCycles(_uiState.value.cycles)
        if (enabled && !careScheduler.notificationsAllowed()) {
            _uiState.value = _uiState.value.copy(
                error = "Notifications are off, so reminders were not scheduled."
            )
        }
    }

    fun setCyclePin(pin: String) {
        if (pin.length !in 4..6 || pin.any { !it.isDigit() }) {
            _uiState.value = _uiState.value.copy(error = "Use a 4 to 6 digit PIN.")
            return
        }
        profileRepository.setPin(pin)
        updateFromCycles(_uiState.value.cycles)
        _uiState.value = _uiState.value.copy(
            successMessage = "PIN saved. It only locks these screens and does not encrypt your records."
        )
    }

    fun clearCyclePin() {
        profileRepository.clearPin()
        updateFromCycles(_uiState.value.cycles)
    }

    fun unlockCycle(pin: String): String? {
        val status = profileRepository.checkPin(pin)
        return status.message
    }

    fun deletePeriod(cycle: Cycle) {
        viewModelScope.launch {
            try {
                repository.deletePeriodRecord(cycle.id)
                _uiState.value = _uiState.value.copy(successMessage = "Period removed from this device.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Could not remove that period: ${e.message}")
            }
        }
    }

    fun updatePeriod(cycle: Cycle, startDateMillis: Long, endDateMillis: Long?) {
        viewModelScope.launch {
            try {
                val today = LocalDate.now(ZoneId.systemDefault())
                val startMillis = datePickerMillisToUtcDateMillis(startDateMillis)
                val start = Instant.ofEpochMilli(startMillis).atZone(ZoneOffset.UTC).toLocalDate()
                val endMillis = endDateMillis?.let(::datePickerMillisToUtcDateMillis)
                val end = endMillis?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                if (start.isAfter(today) || (end != null && (end.isBefore(start) || end.isAfter(today)))) {
                    _uiState.value = _uiState.value.copy(error = "Use a start and end that are not in the future.")
                    return@launch
                }
                val overlap = cycleTrackerService.findOverlappingPeriod(
                    repository.getAllCyclesList(),
                    startMillis,
                    endMillis,
                    excludeCycleId = cycle.id
                )
                if (overlap != null) {
                    _uiState.value = _uiState.value.copy(error = "Those dates overlap another period.")
                    return@launch
                }
                repository.updateCycle(cycle.copy(startDate = startMillis, endDate = endMillis))
                _uiState.value = _uiState.value.copy(successMessage = "Period dates updated.")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Could not update that period: ${e.message}")
            }
        }
    }

    /** Seeds or reconciles the user's starting period with existing history. */
    fun setUpTracking(
        lastPeriodStartDateMillis: Long,
        lastPeriodEndDateMillis: Long?,
        typicalCycleLength: Int,
        typicalBleedingDays: Int
    ) {
        viewModelScope.launch {
            try {
                Log.i(
                    SETUP_LOG,
                    "dialog save rawStart=$lastPeriodStartDateMillis rawEnd=$lastPeriodEndDateMillis " +
                        "length=$typicalCycleLength bleeding=$typicalBleedingDays"
                )
                _uiState.value = _uiState.value.copy(error = null)
                if (typicalCycleLength !in 10..90) {
                    _uiState.value = _uiState.value.copy(error = "Enter a usual cycle length from 10 to 90 days.")
                    return@launch
                }
                if (typicalBleedingDays !in 1..15) {
                    _uiState.value = _uiState.value.copy(error = "Enter a usual period length from 1 to 15 days.")
                    return@launch
                }

                val today = LocalDate.now(ZoneId.systemDefault())
                val startDateMillis = datePickerMillisToUtcDateMillis(lastPeriodStartDateMillis)
                val startDate = Instant.ofEpochMilli(startDateMillis).atZone(ZoneOffset.UTC).toLocalDate()
                Log.i(SETUP_LOG, "normalized start=$startDate ($startDateMillis) today=$today zone=${ZoneId.systemDefault()}")
                if (startDate.isAfter(today)) {
                    Log.w(SETUP_LOG, "rejected future start $startDate")
                    _uiState.value = _uiState.value.copy(error = "Last period start date cannot be in the future.")
                    return@launch
                }

                val endDateMillis = lastPeriodEndDateMillis?.let(::datePickerMillisToUtcDateMillis)
                val endDate = endDateMillis?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                }
                if (endDate != null && (endDate.isBefore(startDate) || endDate.isAfter(today))) {
                    Log.w(SETUP_LOG, "rejected end $endDate")
                    _uiState.value = _uiState.value.copy(
                        error = "Choose a period end date between its start date and today."
                    )
                    return@launch
                }

                val plan = cycleTrackerService.planInitialCycle(
                    existingCycles = repository.getAllCyclesList(),
                    startDate = startDateMillis,
                    endDate = endDateMillis,
                    typicalCycleLength = typicalCycleLength
                )
                if (plan.error != null) {
                    Log.w(SETUP_LOG, "plan rejected: ${plan.error}")
                    _uiState.value = _uiState.value.copy(error = plan.error)
                    return@launch
                }
                plan.cycleToInsert?.let { cycle ->
                    val insertedId = repository.insertCycleIfNoOverlap(cycle)
                    Log.i(SETUP_LOG, "insert id=$insertedId start=${cycle.startDate} end=${cycle.endDate}")
                    if (insertedId == -1L) {
                        _uiState.value = _uiState.value.copy(
                            error = "This period overlaps an existing record. Check History."
                        )
                        return@launch
                    }
                }
                plan.cycleToUpdate?.let { cycle ->
                    Log.i(SETUP_LOG, "update id=${cycle.id} start=${cycle.startDate} end=${cycle.endDate}")
                    repository.updateCycle(cycle)
                }

                val updatedCycles = repository.getAllCyclesList()
                Log.i(
                    SETUP_LOG,
                    "stored=${updatedCycles.joinToString { "#${it.id} ${it.startDate}->${it.endDate}" }}"
                )
                if (updatedCycles.isEmpty()) {
                    _uiState.value = _uiState.value.copy(error = "The starting period was not stored.")
                    return@launch
                }
                updateFromCycles(updatedCycles)
                val display = _currentCycleDisplay.value
                Log.i(SETUP_LOG, "displayDay=${display?.currentDay} phase=${display?.phase}")
                if (display == null) {
                    _uiState.value = _uiState.value.copy(
                        error = "The period was stored, but no current cycle day could be calculated."
                    )
                    return@launch
                }

                if (!profileRepository.saveBaseline(typicalCycleLength, typicalBleedingDays)) {
                    _uiState.value = _uiState.value.copy(
                        error = "The period was stored, but the cycle setup could not be saved on this device."
                    )
                    return@launch
                }
                updateFromCycles(repository.getAllCyclesList())
                trainModel(updatedCycles, repository.getAllMoodsForTraining())
                _uiState.value = _uiState.value.copy(
                    avgCycleLength = cycleTrackerService.estimateCycleLength(
                        updatedCycles,
                        typicalCycleLength
                    ),
                    typicalBleedingDays = typicalBleedingDays,
                    initialSetupComplete = true,
                    error = null,
                    successMessage = "Cycle tracking is set up with your starting data."
                )
                Log.i(SETUP_LOG, "setup complete day=${_currentCycleDisplay.value?.currentDay}")
            } catch (e: Exception) {
                Log.e(SETUP_LOG, "setup failed", e)
                _uiState.value = _uiState.value.copy(
                    error = "Could not save your cycle setup: ${e.message}"
                )
            }
        }
    }

    fun logPeriodStart(startDateMillis: Long? = null) {
        viewModelScope.launch {
            try {
                val today = LocalDate.now(ZoneId.systemDefault())
                val selectedMillis = startDateMillis ?: localDateToUtcDateMillis(today)
                val normalizedStartDate = datePickerMillisToUtcDateMillis(selectedMillis)
                val selectedStartDate = Instant.ofEpochMilli(normalizedStartDate)
                    .atZone(ZoneOffset.UTC).toLocalDate()
                if (selectedStartDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(error = "Period start date cannot be in the future.")
                    return@launch
                }

                val newCycle = Cycle(
                    startDate = normalizedStartDate,
                    endDate = null,
                    avgLength = _uiState.value.avgCycleLength ?: 0
                )
                if (repository.insertCycleIfNoOverlap(newCycle) == -1L) {
                    val overlappingCycle = repository.findOverlappingCycle(normalizedStartDate, null)
                    _uiState.value = _uiState.value.copy(
                        error = if (overlappingCycle?.endDate == null) {
                            "There is already an unended period record. End it before logging another."
                        } else {
                            "This period overlaps an existing record. Check the dates in History."
                        }
                    )
                    return@launch
                }
                _uiState.value = _uiState.value.copy(successMessage = "Period logged successfully")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging period: ${e.message}")
            }
        }
    }

    fun logPeriodEnd(endDateMillis: Long? = null) {
        viewModelScope.launch {
            try {
                val currentCycle = repository.getCurrentCycle()
                if (currentCycle == null || currentCycle.endDate != null) {
                    _uiState.value = _uiState.value.copy(error = "There is no unended period record to finish.")
                    return@launch
                }
                val today = LocalDate.now(ZoneId.systemDefault())
                val selectedMillis = endDateMillis ?: localDateToUtcDateMillis(today)
                val normalizedEndDate = datePickerMillisToUtcDateMillis(selectedMillis)
                val selectedEndDate = Instant.ofEpochMilli(normalizedEndDate)
                    .atZone(ZoneOffset.UTC).toLocalDate()
                val selectedStartDate = Instant.ofEpochMilli(currentCycle.startDate)
                    .atZone(ZoneOffset.UTC).toLocalDate()

                if (selectedEndDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(error = "Period end date cannot be in the future.")
                    return@launch
                }
                if (selectedEndDate.isBefore(selectedStartDate)) {
                    _uiState.value = _uiState.value.copy(
                        error = "Period end date cannot be before its start date."
                    )
                    return@launch
                }
                val overlappingCycle = repository.findOverlappingCycle(
                    startDate = currentCycle.startDate,
                    endDate = normalizedEndDate,
                    excludeCycleId = currentCycle.id
                )
                if (overlappingCycle != null) {
                    _uiState.value = _uiState.value.copy(
                        error = "This end date overlaps another period record. Check History."
                    )
                    return@launch
                }
                repository.updateCycle(currentCycle.copy(endDate = normalizedEndDate))
                _uiState.value = _uiState.value.copy(successMessage = "Period end logged successfully")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging period end: ${e.message}")
            }
        }
    }

    fun setFlowLevel(level: Int) {
        viewModelScope.launch {
            try {
                val cycle = repository.getCurrentCycle()
                if (cycle == null || cycle.endDate != null) {
                    _uiState.value = _uiState.value.copy(
                        error = "Flow can be recorded on the period that is still open."
                    )
                    return@launch
                }
                repository.updateCycle(cycle.copy(flowLevel = level.coerceIn(1, 3)))
                _uiState.value = _uiState.value.copy(successMessage = "Flow recorded", error = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Could not save flow: ${e.message}")
            }
        }
    }

    fun predictMoodForDay(cycleDay: Int, sleepHours: Float? = null, stressLevel: Int? = null) {
        viewModelScope.launch {
            val profile = profileRepository.getProfile()
            _predictedMood.value = moodPredictionService.predictMood(
                cycleDay = cycleDay,
                sleepHours = sleepHours,
                stressLevel = stressLevel,
                cycleLength = _uiState.value.avgCycleLength,
                bleedingDays = profile.typicalBleedingDays ?: _uiState.value.typicalBleedingDays
            )
        }
    }

    private fun generateDailyMessage(cycleDisplay: CycleDisplay) {
        val phase = cycleDisplay.phase ?: return
        viewModelScope.launch {
            _dailyMessage.value = try {
                messageGenerator.getMorningEncouragement(phase, cycleDisplay.currentDay)
            } catch (_: Exception) {
                "Good morning, my love 💕 Take care today ✨"
            }
        }
    }

    private fun trainModel(cycles: List<Cycle>, allMoods: List<com.example.myloveapp.data.models.Mood>) {
        viewModelScope.launch {
            try {
                val profile = profileRepository.getProfile()
                val observations = com.example.myloveapp.services.buildMoodCycleObservations(
                    cycles = cycles,
                    moods = allMoods,
                    cycleTrackerService = cycleTrackerService,
                    typicalCycleLength = profile.typicalCycleLength,
                    typicalBleedingDays = profile.typicalBleedingDays
                        ?: _uiState.value.typicalBleedingDays
                )
                moodPredictionService.trainModel(observations)
                _uiState.value = _uiState.value.copy(
                    mlConfidence = moodPredictionService.getConfidenceLevel(observations.size)
                )
                val display = _currentCycleDisplay.value
                _predictedMood.value = if (display?.phase != null && observations.size >= 5) {
                    moodPredictionService.predictMood(
                        cycleDay = display.currentDay,
                        cycleLength = _uiState.value.avgCycleLength,
                        bleedingDays = profile.typicalBleedingDays ?: _uiState.value.typicalBleedingDays
                    )
                } else null
            } catch (e: Exception) {
                android.util.Log.e("CycleTrackerViewModel", "Error training mood pattern: ${e.message}")
                _predictedMood.value = null
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun clearSuccessMessage() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }
}

data class CycleTrackerUiState(
    val cycles: List<Cycle> = emptyList(),
    val avgCycleLength: Int? = null,
    val typicalBleedingDays: Int? = null,
    val initialSetupComplete: Boolean = false,
    val mlConfidence: String = "Learning your patterns",
    val remindersEnabled: Boolean = false,
    val discreetReminders: Boolean = true,
    val pinEnabled: Boolean = false,
    val fertile: FertileEstimate? = null,
    val inPmsWindow: Boolean = false,
    val insight: CycleInsight? = null,
    val error: String? = null,
    val successMessage: String? = null
)
