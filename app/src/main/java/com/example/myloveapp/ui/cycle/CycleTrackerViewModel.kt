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
import com.example.myloveapp.services.datePickerMillisToLocalStartOfDay
import com.example.myloveapp.services.localDateToDatePickerMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class CycleTrackerViewModel(
    private val repository: CycleRepository,
    private val cycleTrackerService: CycleTrackerService,
    private val moodPredictionService: MoodPredictionService,
    private val messageGenerator: MessageGeneratorService,
    private val profileRepository: CycleProfileRepository
) : ViewModel() {
    private val initialProfile = profileRepository.getProfile()
    private val _uiState = MutableStateFlow(
        CycleTrackerUiState(
            avgCycleLength = initialProfile.typicalCycleLength,
            typicalBleedingDays = initialProfile.typicalBleedingDays,
            initialSetupComplete = initialProfile.setupComplete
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
                .collect { (cycles, moods) ->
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
        val actualBleedingDays = currentCycle?.let { cycle ->
            cycle.endDate?.let { end ->
                val zone = ZoneId.systemDefault()
                val startDate = Instant.ofEpochMilli(cycle.startDate).atZone(zone).toLocalDate()
                val endDate = Instant.ofEpochMilli(end).atZone(zone).toLocalDate()
                (ChronoUnit.DAYS.between(startDate, endDate).toInt() + 1).takeIf { it in 1..15 }
            }
        }
        val bleedingDays = profile.typicalBleedingDays ?: actualBleedingDays

        _uiState.value = _uiState.value.copy(
            cycles = cycles,
            avgCycleLength = cycleLength,
            typicalBleedingDays = bleedingDays,
            initialSetupComplete = profile.setupComplete
        )
        val display = currentCycle?.let {
            cycleTrackerService.getCycleDisplay(it, cycleLength, bleedingDays)
        }
        _currentCycleDisplay.value = display
        val currentProfile = profileRepository.getProfile()
        _predictedMood.value = display?.let {
            moodPredictionService.predictMood(
                cycleDay = it.currentDay,
                cycleLength = cycleLength,
                bleedingDays = currentProfile.typicalBleedingDays ?: bleedingDays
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
    }

    /** Seeds the tracker with the user's last period and usual cycle lengths. */
    fun setUpTracking(
        lastPeriodStartDateMillis: Long,
        lastPeriodEndDateMillis: Long?,
        typicalCycleLength: Int,
        typicalBleedingDays: Int
    ) {
        viewModelScope.launch {
            try {
                if (typicalCycleLength !in 10..90) {
                    _uiState.value = _uiState.value.copy(error = "Enter a usual cycle length from 10 to 90 days.")
                    return@launch
                }
                if (typicalBleedingDays !in 1..15) {
                    _uiState.value = _uiState.value.copy(error = "Enter a usual period length from 1 to 15 days.")
                    return@launch
                }

                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val startDateMillis = datePickerMillisToLocalStartOfDay(lastPeriodStartDateMillis, zone)
                val startDate = Instant.ofEpochMilli(startDateMillis).atZone(zone).toLocalDate()
                if (startDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(error = "Last period start date cannot be in the future.")
                    return@launch
                }

                val endDateMillis = lastPeriodEndDateMillis?.let {
                    datePickerMillisToLocalStartOfDay(it, zone)
                }
                val endDate = endDateMillis?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
                if (endDate != null && (endDate.isBefore(startDate) || endDate.isAfter(today))) {
                    _uiState.value = _uiState.value.copy(
                        error = "Choose a period end date between its start date and today."
                    )
                    return@launch
                }

                val existingCycles = repository.getAllCyclesList()
                val existingForStart = existingCycles.firstOrNull { cycle ->
                    Instant.ofEpochMilli(cycle.startDate).atZone(zone).toLocalDate() == startDate
                }
                if (existingForStart == null) {
                    val initialCycle = Cycle(
                        startDate = startDateMillis,
                        endDate = endDateMillis,
                        avgLength = typicalCycleLength
                    )
                    if (repository.insertCycleIfNoOverlap(initialCycle) == -1L) {
                        _uiState.value = _uiState.value.copy(
                            error = "This period overlaps an existing record. Check History."
                        )
                        return@launch
                    }
                } else if (existingForStart.endDate == null && endDateMillis != null) {
                    val overlappingCycle = repository.findOverlappingCycle(
                        startDate = existingForStart.startDate,
                        endDate = endDateMillis,
                        excludeCycleId = existingForStart.id
                    )
                    if (overlappingCycle != null) {
                        _uiState.value = _uiState.value.copy(
                            error = "This period end date overlaps another record. Check History."
                        )
                        return@launch
                    }
                    repository.updateCycle(existingForStart.copy(endDate = endDateMillis))
                }
                profileRepository.saveBaseline(typicalCycleLength, typicalBleedingDays)
                val updatedCycles = repository.getAllCyclesList()
                updateFromCycles(updatedCycles)
                trainModel(updatedCycles, repository.getAllMoodsForTraining())
                _uiState.value = _uiState.value.copy(
                    avgCycleLength = typicalCycleLength,
                    typicalBleedingDays = typicalBleedingDays,
                    initialSetupComplete = true,
                    successMessage = "Cycle tracking is set up with your starting data."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Could not save your cycle setup: ${e.message}"
                )
            }
        }
    }

    fun logPeriodStart(startDateMillis: Long? = null) {
        viewModelScope.launch {
            try {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val selectedMillis = startDateMillis ?: localDateToDatePickerMillis(today, zone)
                val normalizedStartDate = datePickerMillisToLocalStartOfDay(selectedMillis, zone)
                val selectedStartDate = Instant.ofEpochMilli(normalizedStartDate).atZone(zone).toLocalDate()
                if (selectedStartDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(error = "Period start date cannot be in the future.")
                    return@launch
                }

                val newCycle = Cycle(
                    startDate = normalizedStartDate,
                    endDate = null,
                    avgLength = _uiState.value.avgCycleLength ?: 28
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
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val selectedMillis = endDateMillis ?: localDateToDatePickerMillis(today, zone)
                val normalizedEndDate = datePickerMillisToLocalStartOfDay(selectedMillis, zone)
                val selectedEndDate = Instant.ofEpochMilli(normalizedEndDate).atZone(zone).toLocalDate()
                val selectedStartDate = Instant.ofEpochMilli(currentCycle.startDate).atZone(zone).toLocalDate()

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
                val moodsWithCycleDays = allMoods.mapNotNull { mood ->
                    val cycle = cycles.firstOrNull { it.id == mood.cycleId } ?: return@mapNotNull null
                    val day = cycleTrackerService.getCycleDayAtDate(cycle.startDate, mood.date)
                        ?: return@mapNotNull null
                    mood to day
                }
                val profile = profileRepository.getProfile()
                val cycleLength = _uiState.value.avgCycleLength
                val bleedingDays = profile.typicalBleedingDays ?: _uiState.value.typicalBleedingDays
                val moods = moodsWithCycleDays.map { it.first }
                val days = moodsWithCycleDays.map { it.second }

                moodPredictionService.trainModel(moods, days, cycleLength, bleedingDays)
                _uiState.value = _uiState.value.copy(
                    mlConfidence = moodPredictionService.getConfidenceLevel(moods.size)
                )
                val display = _currentCycleDisplay.value
                _predictedMood.value = if (display != null && moods.size >= 5) {
                    moodPredictionService.predictMood(
                        cycleDay = display.currentDay,
                        cycleLength = cycleLength,
                        bleedingDays = bleedingDays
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
    val error: String? = null,
    val successMessage: String? = null
)
