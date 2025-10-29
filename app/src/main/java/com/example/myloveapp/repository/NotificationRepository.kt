package com.example.myloveapp.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.myloveapp.models.NotificationPreference

/**
 * Repository for managing notification preferences
 */
class NotificationRepository(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "NotificationPrefs"
    }
    
    private val sharedPrefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    /**
     * Get all notification preferences
     */
    fun getAllPreferences(): List<NotificationPreference> {
        val allPreferences = mutableListOf<NotificationPreference>()
        
        // Get all saved notification IDs
        val allKeys = sharedPrefs.all.keys
        
        // Extract unique IDs (format: {id}_{property})
        val uniqueIds = allKeys.mapNotNull { key ->
            key.split("_").dropLast(1).joinToString("_").takeIf { it.isNotBlank() }
        }.toSet()
        
        uniqueIds.forEach { id ->
            NotificationPreference.fromSharedPreferences(sharedPrefs, id)?.let {
                allPreferences.add(it)
            }
        }
        
        return allPreferences
    }
    
    /**
     * Get a specific notification preference
     */
    fun getPreference(id: String): NotificationPreference? {
        return NotificationPreference.fromSharedPreferences(sharedPrefs, id)
    }
    
    /**
     * Save notification preference
     */
    fun savePreference(preference: NotificationPreference) {
        preference.saveToSharedPreferences(sharedPrefs)
    }
    
    /**
     * Delete notification preference
     */
    fun deletePreference(id: String) {
        NotificationPreference.fromSharedPreferences(sharedPrefs, id)?.deleteFromSharedPreferences(sharedPrefs)
    }
    
    /**
     * Check if notifications are enabled globally
     */
    fun areNotificationsEnabled(): Boolean {
        return sharedPrefs.getBoolean("notifications_enabled", true)
    }
    
    /**
     * Set global notification enabled state
     */
    fun setNotificationsEnabled(enabled: Boolean) {
        sharedPrefs.edit().putBoolean("notifications_enabled", enabled).apply()
    }
}

