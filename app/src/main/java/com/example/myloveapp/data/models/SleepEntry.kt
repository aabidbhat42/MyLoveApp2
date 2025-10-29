package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entity representing a sleep entry
 * Tracks sleep and wake times for habit learning
 */
@Entity(tableName = "sleep_entries")
data class SleepEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long, // Date timestamp (date only, no time)
    val sleepTime: Long, // Sleep time in milliseconds
    val wakeTime: Long? = null, // Wake time in milliseconds (nullable if still sleeping)
    val sleepDuration: Long? = null, // Duration in milliseconds (calculated)
    val quality: Int? = null // Sleep quality rating 1-5 (optional)
)

/**
 * Data class for sleep habits learned from user patterns
 */
data class SleepHabit(
    val avgSleepTime: Long, // Average sleep time (milliseconds since midnight)
    val avgWakeTime: Long, // Average wake time (milliseconds since midnight)
    val avgSleepDuration: Long, // Average sleep duration in milliseconds
    val mostCommonSleepTime: Long, // Most frequent sleep time
    val mostCommonWakeTime: Long, // Most frequent wake time
    val confidence: Double // Confidence level 0.0-1.0 based on data points
)

