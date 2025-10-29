package com.example.myloveapp.models

import android.content.SharedPreferences

/**
 * Data class for notification preferences
 */
data class NotificationPreference(
    val id: String,
    val enabled: Boolean = true,
    val title: String,
    val message: String,
    val hour: Int,
    val minute: Int,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val customSound: String? = null
) {
    companion object {
        // Default notification types
        const val TYPE_PRAYER_FAJR = "prayer_fajr"
        const val TYPE_PRAYER_DHUHR = "prayer_dhuhr"
        const val TYPE_PRAYER_ASR = "prayer_asr"
        const val TYPE_PRAYER_MAGHRIB = "prayer_maghrib"
        const val TYPE_PRAYER_ISHA = "prayer_isha"
        const val TYPE_REST = "rest"
        const val TYPE_WATER = "water"
        const val TYPE_CUSTOM = "custom"
        
        fun fromSharedPreferences(prefs: SharedPreferences, id: String): NotificationPreference? {
            if (!prefs.contains("${id}_enabled")) return null
            
            return NotificationPreference(
                id = id,
                enabled = prefs.getBoolean("${id}_enabled", true),
                title = prefs.getString("${id}_title", "") ?: "",
                message = prefs.getString("${id}_message", "") ?: "",
                hour = prefs.getInt("${id}_hour", 0),
                minute = prefs.getInt("${id}_minute", 0),
                soundEnabled = prefs.getBoolean("${id}_sound", true),
                vibrationEnabled = prefs.getBoolean("${id}_vibration", true),
                customSound = prefs.getString("${id}_sound_uri", null)
            )
        }
    }
    
    fun saveToSharedPreferences(prefs: SharedPreferences) {
        prefs.edit().apply {
            putBoolean("${id}_enabled", enabled)
            putString("${id}_title", title)
            putString("${id}_message", message)
            putInt("${id}_hour", hour)
            putInt("${id}_minute", minute)
            putBoolean("${id}_sound", soundEnabled)
            putBoolean("${id}_vibration", vibrationEnabled)
            customSound?.let { putString("${id}_sound_uri", it) }
            apply()
        }
    }
    
    fun deleteFromSharedPreferences(prefs: SharedPreferences) {
        prefs.edit().apply {
            remove("${id}_enabled")
            remove("${id}_title")
            remove("${id}_message")
            remove("${id}_hour")
            remove("${id}_minute")
            remove("${id}_sound")
            remove("${id}_vibration")
            remove("${id}_sound_uri")
            apply()
        }
    }
}

