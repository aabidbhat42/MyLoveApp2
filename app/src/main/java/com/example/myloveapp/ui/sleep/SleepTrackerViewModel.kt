package com.example.myloveapp.ui.sleep

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.SleepEntry
import com.example.myloveapp.data.models.SleepHabit
import com.example.myloveapp.repository.SleepRepository
import com.example.myloveapp.services.SleepService
import com.example.myloveapp.services.SleepHabitLearner
import com.example.myloveapp.services.SleepTimerService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * ViewModel for sleep tracking and timer
 */
class SleepTrackerViewModel(
    private val sleepRepository: SleepRepository,
    private val sleepService: SleepService,
    private val habitLearner: SleepHabitLearner,
    private val sleepTimerService: SleepTimerService
) : ViewModel() {
    
    // UI State
    private val _uiState = MutableStateFlow(SleepTrackerUiState())
    val uiState: StateFlow<SleepTrackerUiState> = _uiState.asStateFlow()
    
    // Sleep timer state
    private val _timerState = MutableStateFlow(TimerState())
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()
    
    // Learned habits
    private val _learnedHabits = MutableStateFlow<SleepHabit?>(null)
    val learnedHabits: StateFlow<SleepHabit?> = _learnedHabits.asStateFlow()
    
    // Current quote for timer
    private val _currentQuote = MutableStateFlow<String?>(null)
    val currentQuote: StateFlow<String?> = _currentQuote.asStateFlow()
    
    init {
        observeSleepEntries()
        learnHabits()
        loadSleepQuote()
    }
    
    /**
     * Observe all sleep entries
     */
    private fun observeSleepEntries() {
        viewModelScope.launch {
            sleepRepository.getAllSleepEntries().collect { entries ->
                _uiState.value = _uiState.value.copy(sleepEntries = entries)
                learnHabits()
            }
        }
    }
    
    /**
     * Learn sleep habits from historical data
     */
    private fun learnHabits() {
        viewModelScope.launch {
            try {
                val entries = sleepRepository.getAllSleepEntriesList()
                val habits = habitLearner.learnHabits(entries)
                _learnedHabits.value = habits
                
                // Update UI with learned times if available
                habits?.let {
                    _uiState.value = _uiState.value.copy(
                        suggestedSleepTime = formatTimeFromMilliseconds(it.mostCommonSleepTime),
                        suggestedWakeTime = formatTimeFromMilliseconds(it.mostCommonWakeTime),
                        habitConfidence = habitLearner.getConfidenceLevel(it.confidence)
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("SleepTrackerViewModel", "Error learning habits: ${e.message}")
            }
        }
    }
    
    /**
     * Start sleep timer
     */
    fun startSleepTimer(durationMinutes: Int) {
        viewModelScope.launch {
            _timerState.value = _timerState.value.copy(
                isRunning = true,
                durationSeconds = durationMinutes * 60,
                remainingSeconds = durationMinutes * 60
            )
            
            loadSleepQuote()
        }
    }
    
    /**
     * Stop sleep timer
     */
    fun stopSleepTimer() {
        _timerState.value = _timerState.value.copy(isRunning = false)
    }
    
    /**
     * Log sleep time
     */
    fun logSleepTime() {
        viewModelScope.launch {
            try {
                val today = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                
                val sleepTime = Calendar.getInstance().timeInMillis
                
                // Check if entry exists for today
                val existing = sleepRepository.getSleepEntryForDate(today)
                val entry = if (existing != null) {
                    existing.copy(sleepTime = sleepTime)
                } else {
                    SleepEntry(
                        date = today,
                        sleepTime = sleepTime
                    )
                }
                
                if (existing != null) {
                    sleepRepository.updateSleepEntry(entry)
                } else {
                    sleepRepository.insertSleepEntry(entry)
                }
                
                _uiState.value = _uiState.value.copy(
                    successMessage = "Sleep time logged"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error logging sleep time: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Log wake time
     */
    fun logWakeTime() {
        viewModelScope.launch {
            try {
                val today = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                
                val wakeTime = Calendar.getInstance().timeInMillis
                
                val existing = sleepRepository.getSleepEntryForDate(today)
                if (existing != null) {
                    val sleepDuration = wakeTime - existing.sleepTime
                    val updated = existing.copy(
                        wakeTime = wakeTime,
                        sleepDuration = sleepDuration
                    )
                    sleepRepository.updateSleepEntry(updated)
                    
                    _uiState.value = _uiState.value.copy(
                        successMessage = "Wake time logged"
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        error = "No sleep time logged for today"
                    )
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error logging wake time: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Schedule sleep reminder
     */
    fun scheduleSleepReminder(hour: Int, minute: Int, message: String) {
        sleepService.scheduleSleepReminder(hour, minute, message)
        _uiState.value = _uiState.value.copy(
            successMessage = "Sleep reminder scheduled for ${String.format("%02d:%02d", hour, minute)}"
        )
    }
    
    /**
     * Schedule wake alarm
     */
    fun scheduleWakeAlarm(hour: Int, minute: Int, message: String) {
        sleepService.scheduleWakeAlarm(hour, minute, message)
        _uiState.value = _uiState.value.copy(
            successMessage = "Wake reminder scheduled for ${String.format("%02d:%02d", hour, minute)}"
        )
    }
    
    /**
     * Cancel sleep reminder
     */
    fun cancelSleepReminder() {
        sleepService.cancelSleepReminder()
        _uiState.value = _uiState.value.copy(successMessage = "Sleep reminder cancelled")
    }
    
    /**
     * Cancel wake alarm
     */
    fun cancelWakeAlarm() {
        sleepService.cancelWakeAlarm()
        _uiState.value = _uiState.value.copy(successMessage = "Wake reminder cancelled")
    }
    
    /**
     * Load sleep quote for timer
     */
    fun loadSleepQuote() {
        viewModelScope.launch {
            try {
                val quote = sleepTimerService.getSleepQuote()
                _currentQuote.value = quote
            } catch (e: Exception) {
                _currentQuote.value = "Close your eyes, my world. Tomorrow waits for you softly 🌙"
            }
        }
    }
    
    /**
     * Get morning message
     */
    fun getMorningMessage(): String {
        return sleepTimerService.getMorningMessage()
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
    
    /**
     * Format time from milliseconds since midnight
     */
    private fun formatTimeFromMilliseconds(msSinceMidnight: Long): String {
        val hours = (msSinceMidnight / (60 * 60 * 1000)).toInt()
        val minutes = ((msSinceMidnight % (60 * 60 * 1000)) / (60 * 1000)).toInt()
        return String.format("%02d:%02d", hours, minutes)
    }
}

/**
 * UI State for sleep tracker
 */
data class SleepTrackerUiState(
    val sleepEntries: List<SleepEntry> = emptyList(),
    val suggestedSleepTime: String? = null,
    val suggestedWakeTime: String? = null,
    val habitConfidence: String? = null,
    val error: String? = null,
    val successMessage: String? = null
)

/**
 * Timer state
 */
data class TimerState(
    val isRunning: Boolean = false,
    val durationSeconds: Int = 0,
    val remainingSeconds: Int = 0
)

