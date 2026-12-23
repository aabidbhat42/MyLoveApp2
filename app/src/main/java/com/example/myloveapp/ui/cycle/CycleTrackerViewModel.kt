package com.example.myloveapp.ui.cycle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CycleDisplay
import com.example.myloveapp.repository.CycleRepository
import com.example.myloveapp.services.CycleTrackerService
import com.example.myloveapp.services.MoodPredictionService
import com.example.myloveapp.services.MessageGeneratorService
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * ViewModel for cycle tracking feature
 * Manages cycle data, predictions, and mood monitoring
 */
class CycleTrackerViewModel(
    private val repository: CycleRepository,
    private val cycleTrackerService: CycleTrackerService,
    private val moodPredictionService: MoodPredictionService,
    private val messageGenerator: MessageGeneratorService
) : ViewModel() {
    
    // UI State
    private val _uiState = MutableStateFlow(CycleTrackerUiState())
    val uiState: StateFlow<CycleTrackerUiState> = _uiState.asStateFlow()
    
    // Current cycle display (day, phase, predictions)
    private val _currentCycleDisplay = MutableStateFlow<CycleDisplay?>(null)
    val currentCycleDisplay: StateFlow<CycleDisplay?> = _currentCycleDisplay.asStateFlow()
    
    // Predicted mood
    private val _predictedMood = MutableStateFlow<Pair<MoodType, Double>?>(null)
    val predictedMood: StateFlow<Pair<MoodType, Double>?> = _predictedMood.asStateFlow()
    
    // Daily message
    private val _dailyMessage = MutableStateFlow<String?>(null)
    val dailyMessage: StateFlow<String?> = _dailyMessage.asStateFlow()
    
    init {
        loadCurrentCycle()
        observeCycles()
    }
    
    /**
     * Load current cycle and update display
     */
    fun loadCurrentCycle() {
        viewModelScope.launch {
            try {
                val currentCycle = repository.getCurrentCycle()
                if (currentCycle != null) {
                    val historicalCycles = repository.getAllCyclesList()
                    val avgLength = cycleTrackerService.calculateAverageCycleLength(historicalCycles)
                    val cycleDisplay = cycleTrackerService.getCycleDisplay(currentCycle, avgLength)
                    _currentCycleDisplay.value = cycleDisplay
                    
                    // Predict mood
                    cycleDisplay?.let {
                        predictMoodForDay(it.currentDay)
                        generateDailyMessage(it)
                    }
                } else {
                    _currentCycleDisplay.value = null
                }
                
                // Train ML model with historical data
                trainModel()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error loading cycle: ${e.message}")
            }
        }
    }
    
    /**
     * Observe all cycles for calendar view
     */
    private fun observeCycles() {
        viewModelScope.launch {
            repository.getAllCycles().collect { cycles ->
                _uiState.value = _uiState.value.copy(cycles = cycles)
                
                // Update average cycle length
                val avgLength = cycleTrackerService.calculateAverageCycleLength(cycles)
                _uiState.value = _uiState.value.copy(avgCycleLength = avgLength)
            }
        }
    }
    
    /**
     * Start a new period
     */
    fun logPeriodStart(startDate: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            try {
                val zone = java.time.ZoneId.systemDefault()
                val today = java.time.LocalDate.now(zone)
                val selectedStartDate = java.time.Instant.ofEpochMilli(startDate)
                    .atZone(zone).toLocalDate()
                val normalizedStartDate = selectedStartDate.atStartOfDay(zone)
                    .toInstant().toEpochMilli()
                if (selectedStartDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(
                        error = "Period start date cannot be in the future."
                    )
                    return@launch
                }

                val newCycle = Cycle(
                    startDate = normalizedStartDate,
                    endDate = null,
                    avgLength = _uiState.value.avgCycleLength
                )
                val insertedId = repository.insertCycleIfNoOverlap(newCycle)
                if (insertedId == -1L) {
                    val overlappingCycle = repository.findOverlappingCycle(normalizedStartDate, null)
                    _uiState.value = _uiState.value.copy(
                        error = if (overlappingCycle?.endDate == null) {
                            "There is already an active period. End it before logging another."
                        } else {
                            "This period overlaps an existing record. Check the dates in History."
                        }
                    )
                    return@launch
                }
                loadCurrentCycle()
                _uiState.value = _uiState.value.copy(
                    successMessage = "Period logged successfully"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging period: ${e.message}")
            }
        }
    }
    
    /**
     * End current period
     */
    fun logPeriodEnd(endDate: Long = System.currentTimeMillis()) {
        viewModelScope.launch {
            try {
                val currentCycle = repository.getCurrentCycle()
                if (currentCycle == null || currentCycle.endDate != null) {
                    _uiState.value = _uiState.value.copy(
                        error = "There is no active period to end."
                    )
                    return@launch
                }
                val zone = java.time.ZoneId.systemDefault()
                val today = java.time.LocalDate.now(zone)
                val selectedEndDate = java.time.Instant.ofEpochMilli(endDate)
                    .atZone(zone).toLocalDate()
                val normalizedEndDate = selectedEndDate.atStartOfDay(zone)
                    .toInstant().toEpochMilli()
                val selectedStartDate = java.time.Instant.ofEpochMilli(currentCycle.startDate)
                    .atZone(zone).toLocalDate()
                if (selectedEndDate.isAfter(today)) {
                    _uiState.value = _uiState.value.copy(
                        error = "Period end date cannot be in the future."
                    )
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

                val updatedCycle = currentCycle.copy(endDate = normalizedEndDate)
                repository.updateCycle(updatedCycle)
                loadCurrentCycle()
                _uiState.value = _uiState.value.copy(
                    successMessage = "Period end logged successfully"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging period end: ${e.message}")
            }
        }
    }
    
    /**
     * Predict mood for a specific cycle day
     */
    fun predictMoodForDay(cycleDay: Int, sleepHours: Float? = null, stressLevel: Int? = null) {
        viewModelScope.launch {
            try {
                val prediction = moodPredictionService.predictMood(cycleDay, sleepHours, stressLevel)
                _predictedMood.value = prediction
            } catch (e: Exception) {
                // If prediction fails, set default
                _predictedMood.value = Pair(MoodType.RELAXED, 0.5)
            }
        }
    }
    
    /**
     * Generate daily message based on phase and mood
     */
    private fun generateDailyMessage(cycleDisplay: CycleDisplay) {
        viewModelScope.launch {
            try {
                val message = messageGenerator.getMorningEncouragement(
                    cycleDisplay.phase,
                    cycleDisplay.currentDay
                )
                _dailyMessage.value = message
            } catch (e: Exception) {
                _dailyMessage.value = "Good morning, my love 💕 Take care today ✨"
            }
        }
    }
    
    /**
     * Train ML model with historical data
     */
    private fun trainModel() {
        viewModelScope.launch {
            try {
                val moods = repository.getAllMoodsForTraining()
                if (moods.isEmpty()) return@launch
                
                // Get cycle days for each mood
                val cycles = repository.getAllCyclesList()
                val cycleDays = mutableListOf<Int>()
                
                moods.forEach { mood ->
                    val cycle = cycles.find { it.id == mood.cycleId }
                    cycle?.let {
                        val day = cycleTrackerService.getCurrentCycleDay(it.startDate)
                        cycleDays.add(day ?: 14) // Default to mid-cycle if can't calculate
                    }
                }
                
                moodPredictionService.trainModel(moods, cycleDays)
                
                // Update confidence level
                val confidence = moodPredictionService.getConfidenceLevel(moods.size)
                _uiState.value = _uiState.value.copy(mlConfidence = confidence)
            } catch (e: Exception) {
                // Silent fail for training
                android.util.Log.e("CycleTrackerViewModel", "Error training model: ${e.message}")
            }
        }
    }
    
    /**
     * Clear error message
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    /**
     * Clear success message
     */
    fun clearSuccessMessage() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }
}

/**
 * UI State for cycle tracker
 */
data class CycleTrackerUiState(
    val cycles: List<Cycle> = emptyList(),
    val avgCycleLength: Int = 28,
    val mlConfidence: String = "Low (< 5 entries)",
    val error: String? = null,
    val successMessage: String? = null
)

