package com.example.myloveapp.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.models.NotificationPreference
import com.example.myloveapp.repository.NotificationRepository
import com.example.myloveapp.services.NotificationScheduler
import com.example.myloveapp.services.PrayerTimeService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class NotificationSettingsUiState(
    val preferences: List<NotificationPreference> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val notificationsEnabled: Boolean = true,
    val prayerCity: String = "Srinagar",
    val prayerCountry: String = "India"
)

class NotificationSettingsViewModel(
    private val repository: NotificationRepository,
    private val scheduler: NotificationScheduler,
    private val prayerTimeService: PrayerTimeService
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(NotificationSettingsUiState())
    val uiState: StateFlow<NotificationSettingsUiState> = _uiState
    
    init {
        loadPreferences()
    }
    
    private fun loadPreferences() {
        viewModelScope.launch {
            try {
                val prefs = repository.getAllPreferences()
                val notificationsEnabled = repository.areNotificationsEnabled()
                val location = repository.getPrayerLocation()
                
                _uiState.value = _uiState.value.copy(
                    preferences = prefs,
                    notificationsEnabled = notificationsEnabled,
                    prayerCity = location.first,
                    prayerCountry = location.second
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to load notifications: ${e.message}"
                )
            }
        }
    }
    
    fun savePreference(preference: NotificationPreference) {
        viewModelScope.launch {
            try {
                repository.savePreference(preference)
                if (preference.enabled && _uiState.value.notificationsEnabled) {
                    scheduler.scheduleRecurringNotification(preference)
                } else {
                    scheduler.cancelNotification(preference.id)
                }
                loadPreferences()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to save notification: ${e.message}"
                )
            }
        }
    }
    
    fun deletePreference(id: String) {
        viewModelScope.launch {
            try {
                repository.deletePreference(id)
                scheduler.cancelNotification(id)
                loadPreferences()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to delete notification: ${e.message}"
                )
            }
        }
    }
    
    fun toggleNotifications(enabled: Boolean) {
        repository.setNotificationsEnabled(enabled)
        _uiState.value = _uiState.value.copy(notificationsEnabled = enabled)
        
        if (enabled) {
            // Reschedule all enabled notifications
            _uiState.value.preferences.forEach { pref ->
                if (pref.enabled) {
                    scheduler.scheduleRecurringNotification(pref)
                }
            }
        } else {
            // Cancel all notifications
            scheduler.cancelAllNotifications()
        }
    }
    
    fun savePrayerLocation(city: String, country: String) {
        val cleanCity = city.trim()
        val cleanCountry = country.trim()
        if (cleanCity.isBlank() || cleanCountry.isBlank()) {
            _uiState.value = _uiState.value.copy(error = "Enter both a city and country.")
            return
        }
        repository.savePrayerLocation(cleanCity, cleanCountry)
        _uiState.value = _uiState.value.copy(prayerCity = cleanCity, prayerCountry = cleanCountry)
    }

    fun schedulePrayerNotifications() {
        viewModelScope.launch {
            try {
                val location = repository.getPrayerLocation()
                val method = repository.getPrayerCalculationMethod()
                val school = repository.getPrayerSchool()
                scheduler.schedulePrayerNotifications(
                    prayerTimeService, location.first, location.second, method, school
                )
                loadPreferences()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Failed to schedule prayer notifications: ${e.message}"
                )
            }
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

