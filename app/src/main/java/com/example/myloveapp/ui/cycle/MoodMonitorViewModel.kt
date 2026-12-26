package com.example.myloveapp.ui.cycle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import com.example.myloveapp.repository.CycleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

internal fun Mood.withEdits(
    moodType: MoodType,
    notes: String,
    sleepHours: Float?,
    stressLevel: Int?
): Mood = copy(
    moodType = moodType,
    notes = notes,
    sleepHours = sleepHours,
    stressLevel = stressLevel
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MoodMonitorViewModel(
    private val repository: CycleRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(MoodMonitorUiState())
    val uiState: StateFlow<MoodMonitorUiState> = _uiState.asStateFlow()

    val recentMoods: StateFlow<List<Mood>> = repository.getAllMoods()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentSymptoms: StateFlow<List<Symptom>> = repository.getAllSymptoms()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun logMood(
        moodType: MoodType,
        notes: String = "",
        sleepHours: Float? = null,
        stressLevel: Int? = null
    ) {
        viewModelScope.launch {
            try {
                if (sleepHours != null && (!sleepHours.isFinite() || sleepHours !in 0f..24f)) {
                    _uiState.value = _uiState.value.copy(error = "Sleep hours must be between 0 and 24.")
                    return@launch
                }
                if (stressLevel != null && stressLevel !in 1..5) {
                    _uiState.value = _uiState.value.copy(error = "Stress must be rated from 1 to 5.")
                    return@launch
                }
                val cycle = repository.getCurrentCycle()
                if (cycle == null) {
                    _uiState.value = _uiState.value.copy(
                        error = "Add your first period start before logging mood or symptoms."
                    )
                    return@launch
                }

                val today = LocalDate.now(ZoneId.systemDefault())
                val todayStart = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                val tomorrowStart = today.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                val existingMood = repository.getMoodOnDate(todayStart, tomorrowStart)
                val mood = if (existingMood != null) {
                    existingMood.withEdits(
                        moodType = moodType,
                        notes = notes,
                        sleepHours = sleepHours,
                        stressLevel = stressLevel
                    )
                } else {
                    Mood(
                        cycleId = cycle.id,
                        date = todayStart,
                        moodType = moodType,
                        notes = notes,
                        sleepHours = sleepHours,
                        stressLevel = stressLevel
                    )
                }
                if (existingMood != null) repository.updateMood(mood) else repository.insertMood(mood)
                _uiState.value = _uiState.value.copy(successMessage = "Mood logged successfully", error = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging mood: ${e.message}")
            }
        }
    }

    fun logSymptom(symptomType: SymptomType, intensity: Int, customLabel: String? = null) {
        viewModelScope.launch {
            try {
                if (intensity !in 1..5) {
                    _uiState.value = _uiState.value.copy(error = "Symptom intensity must be rated from 1 to 5.")
                    return@launch
                }
                val cycle = repository.getCurrentCycle()
                if (cycle == null) {
                    _uiState.value = _uiState.value.copy(
                        error = "Add your first period start before logging mood or symptoms."
                    )
                    return@launch
                }
                val today = LocalDate.now(ZoneId.systemDefault())
                val symptom = Symptom(
                    cycleId = cycle.id,
                    date = today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                    symptomType = symptomType,
                    intensity = intensity,
                    customLabel = customLabel?.trim()?.takeIf { it.isNotEmpty() }
                )
                repository.insertSymptom(symptom)
                android.util.Log.i("CycleSetup", "symptom stored type=$symptomType cycle=${cycle.id} date=${symptom.date}")
                _uiState.value = _uiState.value.copy(successMessage = "Symptom logged successfully", error = null)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(error = "Error logging symptom: ${e.message}")
            }
        }
    }

    fun deleteMood(mood: Mood) {
        viewModelScope.launch {
            try {
                val removed = repository.deleteMood(mood)
                android.util.Log.i("CycleTest", "deleteMood id=${mood.id} removed=$removed")
                if (removed == 0) {
                    _uiState.value = _uiState.value.copy(error = "That mood record was not removed.")
                } else {
                    _uiState.value = _uiState.value.copy(successMessage = "Mood entry deleted", error = null)
                }
            } catch (e: Exception) {
                android.util.Log.e("CycleTest", "deleteMood id=${mood.id} failed", e)
                _uiState.value = _uiState.value.copy(error = "Error deleting mood: ${e.message}")
            }
        }
    }

    fun deleteSymptom(symptom: Symptom) {
        viewModelScope.launch {
            try {
                val removed = repository.deleteSymptom(symptom)
                android.util.Log.i("CycleTest", "deleteSymptom id=${symptom.id} removed=$removed")
                if (removed == 0) {
                    _uiState.value = _uiState.value.copy(error = "That symptom record was not removed.")
                } else {
                    _uiState.value = _uiState.value.copy(successMessage = "Symptom entry deleted", error = null)
                }
            } catch (e: Exception) {
                android.util.Log.e("CycleTest", "deleteSymptom id=${symptom.id} failed", e)
                _uiState.value = _uiState.value.copy(error = "Error deleting symptom: ${e.message}")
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

data class MoodMonitorUiState(
    val error: String? = null,
    val successMessage: String? = null
)
