package com.example.myloveapp.ui.cycle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import com.example.myloveapp.repository.CycleRepository
import com.example.myloveapp.services.CycleTrackerService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * ViewModel for mood monitoring and logging
 * Handles mood entries, symptoms, and historical data
 */
class MoodMonitorViewModel(
    private val repository: CycleRepository,
    private val cycleTrackerService: CycleTrackerService
) : ViewModel() {
    
    // Current cycle ID
    private val _currentCycleId = MutableStateFlow<Long?>(null)
    
    // UI State
    private val _uiState = MutableStateFlow(MoodMonitorUiState())
    val uiState: StateFlow<MoodMonitorUiState> = _uiState.asStateFlow()
    
    // Recent moods
    private val _recentMoods = MutableStateFlow<List<Mood>>(emptyList())
    val recentMoods: StateFlow<List<Mood>> = _recentMoods.asStateFlow()
    
    // Recent symptoms
    private val _recentSymptoms = MutableStateFlow<List<Symptom>>(emptyList())
    val recentSymptoms: StateFlow<List<Symptom>> = _recentSymptoms.asStateFlow()
    
    init {
        loadCurrentCycle()
        loadRecentData()
    }
    
    /**
     * Load current cycle ID
     */
    private fun loadCurrentCycle() {
        viewModelScope.launch {
            val cycle = repository.getCurrentCycle()
            _currentCycleId.value = cycle?.id
        }
    }
    
    /**
     * Load recent moods and symptoms
     */
    fun loadRecentData() {
        viewModelScope.launch {
            _currentCycleId.value?.let { cycleId ->
                repository.getMoodsForCycle(cycleId).collect { moods ->
                    _recentMoods.value = moods
                }
            }
        }
        
        viewModelScope.launch {
            _currentCycleId.value?.let { cycleId ->
                repository.getSymptomsForCycle(cycleId).collect { symptoms ->
                    _recentSymptoms.value = symptoms
                }
            }
        }
    }
    
    /**
     * Log a mood entry
     */
    fun logMood(
        moodType: MoodType,
        notes: String = "",
        sleepHours: Float? = null,
        stressLevel: Int? = null
    ) {
        viewModelScope.launch {
            try {
                val currentCycleId = _currentCycleId.value
                    ?: run {
                        _uiState.value = _uiState.value.copy(error = "No active cycle. Please log period start first.")
                        return@launch
                    }
                
                val today = Calendar.getInstance()
                val todayStart = today.apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                
                val todayEnd = todayStart + (24 * 60 * 60 * 1000) - 1
                
                // Check if mood already logged today
                val existingMood = repository.getMoodOnDate(todayStart, todayEnd)
                
                val mood = if (existingMood != null) {
                    existingMood.copy(
                        moodType = moodType,
                        notes = notes,
                        sleepHours = sleepHours,
                        stressLevel = stressLevel
                    )
                } else {
                    Mood(
                        cycleId = currentCycleId,
                        date = Calendar.getInstance().timeInMillis,
                        moodType = moodType,
                        notes = notes,
                        sleepHours = sleepHours,
                        stressLevel = stressLevel
                    )
                }
                
                if (existingMood != null) {
                    repository.updateMood(mood)
                } else {
                    repository.insertMood(mood)
                }
                
                _uiState.value = _uiState.value.copy(
                    successMessage = "Mood logged successfully",
                    error = null
                )
                
                loadRecentData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging mood: ${e.message}")
            }
        }
    }
    
    /**
     * Log a symptom
     */
    fun logSymptom(symptomType: SymptomType, intensity: Int) {
        viewModelScope.launch {
            try {
                val currentCycleId = _currentCycleId.value
                    ?: run {
                        _uiState.value = _uiState.value.copy(error = "No active cycle. Please log period start first.")
                        return@launch
                    }
                
                val symptom = Symptom(
                    cycleId = currentCycleId,
                    date = Calendar.getInstance().timeInMillis,
                    symptomType = symptomType,
                    intensity = intensity.coerceIn(1, 5)
                )
                
                repository.insertSymptom(symptom)
                
                _uiState.value = _uiState.value.copy(
                    successMessage = "Symptom logged successfully",
                    error = null
                )
                
                loadRecentData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging symptom: ${e.message}")
            }
        }
    }
    
    /**
     * Delete a mood entry
     */
    fun deleteMood(mood: Mood) {
        viewModelScope.launch {
            try {
                repository.deleteMood(mood)
                loadRecentData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error deleting mood: ${e.message}")
            }
        }
    }
    
    /**
     * Delete a symptom
     */
    fun deleteSymptom(symptom: Symptom) {
        viewModelScope.launch {
            try {
                repository.deleteSymptom(symptom)
                loadRecentData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error deleting symptom: ${e.message}")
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
 * UI State for mood monitor
 */
data class MoodMonitorUiState(
    val error: String? = null,
    val successMessage: String? = null
)

