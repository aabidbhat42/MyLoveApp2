package com.example.myloveapp.services

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import com.example.myloveapp.data.models.SpecialDate
import com.example.myloveapp.repository.SpecialDateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Service for handling special date celebrations
 */
class SpecialDateService(
    private val context: Context,
    private val repository: SpecialDateRepository,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main)
) {
    
    companion object {
        private const val TAG = "SpecialDateService"
    }
    
    private var mediaPlayer: MediaPlayer? = null
    
    /**
     * Check if today is a special date and return it
     */
    suspend fun checkToday(): SpecialDate? {
        return repository.getTodaySpecialDate()
    }
    
    /**
     * Initialize default special dates if they don't exist
     */
    suspend fun initializeDefaultDates() {
        val existingDates = repository.getAllDates().first()
        
        // Default special dates: Nov 2, Apr 4, Nov 9, Nov 24
        val defaultDates = listOf(
            SpecialDate(
                month = 11,
                day = 2,
                title = "Special Day",
                message = "Another beautiful day with you, my love 💕",
                themeColor = "#FFD4AF37"
            ),
            SpecialDate(
                month = 4,
                day = 4,
                title = "Special Day",
                message = "Every moment with you is a blessing 🌟",
                themeColor = "#FFFFB6C1"
            ),
            SpecialDate(
                month = 11,
                day = 9,
                title = "Special Day",
                message = "You make every day special, my sunshine ☀️",
                themeColor = "#FFD4AF37"
            ),
            SpecialDate(
                month = 11,
                day = 24,
                title = "Special Day",
                message = "Forever grateful for you, my love ❤️",
                themeColor = "#FFD4AF37"
            )
        )
        
        // Only insert dates that don't already exist
        val existingPairs = existingDates.map { it.month to it.day }.toSet()
        val newDates = defaultDates.filter { (it.month to it.day) !in existingPairs }
        
        if (newDates.isNotEmpty()) {
            repository.insertAll(newDates)
            Log.d(TAG, "Initialized ${newDates.size} default special dates")
        }
    }
    
    /**
     * Play background audio if available
     */
    fun playAudio(audioUrl: String?) {
        if (audioUrl.isNullOrBlank()) return
        
        try {
            stopAudio() // Stop any currently playing audio
            
            // For now, we'll implement a placeholder
            // In production, you'd load from assets or URL
            Log.d(TAG, "Audio playback requested for: $audioUrl")
            
            // TODO: Implement actual audio playback
            // For assets: MediaPlayer.create(context, R.raw.special_date_music)
            // For URLs: mediaPlayer.setDataSource(audioUrl)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing audio: ${e.message}", e)
        }
    }
    
    /**
     * Stop any playing audio
     */
    fun stopAudio() {
        mediaPlayer?.release()
        mediaPlayer = null
    }
    
    /**
     * Cleanup resources
     */
    fun cleanup() {
        stopAudio()
    }
}

