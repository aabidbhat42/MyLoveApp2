package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Calendar

/**
 * Entity representing a special date to celebrate
 */
@Entity(tableName = "special_dates")
data class SpecialDate(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    
    /** Month (1-12) */
    val month: Int,
    
    /** Day of month (1-31) */
    val day: Int,
    
    /** Title of the special date (e.g., "Our Anniversary", "Your Birthday") */
    val title: String,
    
    /** Personalized message to display */
    val message: String,
    
    /** Optional: URL or path to background music/audio */
    val audioUrl: String? = null,
    
    /** Whether this special date is enabled */
    val enabled: Boolean = true,
    
    /** Custom gold/pink color theme (hex color) */
    val themeColor: String = "#FFD4AF37" // Default gold
)

/**
 * Check if today matches this special date
 */
fun SpecialDate.isToday(): Boolean {
    val today = Calendar.getInstance()
    return today.get(Calendar.MONTH) + 1 == month && // Calendar.MONTH is 0-based
           today.get(Calendar.DAY_OF_MONTH) == day
}

/**
 * Get formatted date string (e.g., "Nov 2", "Apr 4")
 */
fun SpecialDate.getFormattedDate(): String {
    val monthNames = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
    val daySuffix = when (day) {
        1, 21, 31 -> "st"
        2, 22 -> "nd"
        3, 23 -> "rd"
        else -> "th"
    }
    return "${monthNames[month - 1]} ${day}$daySuffix"
}

