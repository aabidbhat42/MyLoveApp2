package com.example.myloveapp.ui.specialdates

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.SpecialDate
import com.example.myloveapp.repository.SpecialDateRepository
import com.example.myloveapp.services.SpecialDateService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for special dates
 */
class SpecialDateViewModel(
    private val repository: SpecialDateRepository,
    private val specialDateService: SpecialDateService
) : ViewModel() {
    
    companion object {
        private const val TAG = "SpecialDateViewModel"
    }
    
    private val _todaySpecialDate = MutableStateFlow<SpecialDate?>(null)
    val todaySpecialDate: StateFlow<SpecialDate?> = _todaySpecialDate.asStateFlow()
    
    private val _showCelebration = MutableStateFlow(false)
    val showCelebration: StateFlow<Boolean> = _showCelebration.asStateFlow()
    
    init {
        checkToday()
    }
    
    /**
     * Check if today is a special date
     */
    fun checkToday() {
        viewModelScope.launch {
            try {
                // Initialize default dates if needed
                specialDateService.initializeDefaultDates()
                
                // Check for today's special date
                val todayDate = specialDateService.checkToday()
                _todaySpecialDate.value = todayDate
                
                if (todayDate != null) {
                    Log.d(TAG, "Today is a special date: ${todayDate.title}")
                    _showCelebration.value = true
                    
                    // Play audio if available
                    if (!todayDate.audioUrl.isNullOrBlank()) {
                        specialDateService.playAudio(todayDate.audioUrl)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error checking special date: ${e.message}", e)
            }
        }
    }
    
    /**
     * Dismiss the celebration dialog
     */
    fun dismissCelebration() {
        _showCelebration.value = false
        specialDateService.stopAudio()
    }
    
    override fun onCleared() {
        super.onCleared()
        specialDateService.cleanup()
    }
}

