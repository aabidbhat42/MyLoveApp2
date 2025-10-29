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
    val notificationsEnabled: Boolean = true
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
                
                _uiState.value = _uiState.value.copy(
                    preferences = prefs,
                    notificationsEnabled = notificationsEnabled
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
    
    fun schedulePrayerNotifications(latitude: Double = 0.0, longitude: Double = 0.0) {
        viewModelScope.launch {
            try {
                scheduler.schedulePrayerNotifications(prayerTimeService, latitude, longitude)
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

