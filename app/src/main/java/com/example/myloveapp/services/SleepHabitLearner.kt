package com.example.myloveapp.services

import android.util.Log
import com.example.myloveapp.data.models.SleepEntry
import com.example.myloveapp.data.models.SleepHabit
import java.util.Calendar

/**
 * Service for learning sleep habits from user patterns
 * 
 * Analyzes historical sleep data to determine:
 * - Average sleep/wake times
 * - Most common patterns
 * - Adaptive scheduling suggestions
 */
class SleepHabitLearner {
    
    companion object {
        private const val TAG = "SleepHabitLearner"
        private const val MIN_DATA_POINTS = 5 // Minimum entries needed for reliable patterns
    }
    
    /**
     * Learn sleep habits from historical entries
     * 
     * @param sleepEntries List of past sleep entries
     * @return Learned sleep habit pattern, or null if insufficient data
     */
    fun learnHabits(sleepEntries: List<SleepEntry>): SleepHabit? {
        if (sleepEntries.size < MIN_DATA_POINTS) {
            Log.d(TAG, "Not enough data for habit learning (need at least $MIN_DATA_POINTS entries)")
            return null
        }
        
        try {
            // Filter valid entries (with both sleep and wake times)
            val validEntries = sleepEntries.filter { 
                it.sleepTime > 0 && it.wakeTime != null && it.wakeTime > it.sleepTime
            }
            
            if (validEntries.isEmpty()) {
                return null
            }
            
            // Calculate average sleep time (time since midnight in milliseconds)
            val sleepTimes = validEntries.map { entry ->
                getTimeSinceMidnight(entry.sleepTime)
            }
            val avgSleepTime = sleepTimes.average().toLong()
            val mostCommonSleepTime = sleepTimes.groupingBy { it }.eachCount()
                .maxByOrNull { it.value }?.key ?: avgSleepTime
            
            // Calculate average wake time
            val wakeTimes = validEntries.map { entry ->
                getTimeSinceMidnight(entry.wakeTime!!)
            }
            val avgWakeTime = wakeTimes.average().toLong()
            val mostCommonWakeTime = wakeTimes.groupingBy { it }.eachCount()
                .maxByOrNull { it.value }?.key ?: avgWakeTime
            
            // Calculate average sleep duration
            val durations = validEntries.mapNotNull { entry ->
                entry.sleepDuration ?: (entry.wakeTime!! - entry.sleepTime)
            }
            val avgSleepDuration = durations.average().toLong()
            
            // Calculate confidence based on data consistency
            val confidence = calculateConfidence(validEntries, sleepTimes, wakeTimes)
            
            return SleepHabit(
                avgSleepTime = avgSleepTime,
                avgWakeTime = avgWakeTime,
                avgSleepDuration = avgSleepDuration,
                mostCommonSleepTime = mostCommonSleepTime,
                mostCommonWakeTime = mostCommonWakeTime,
                confidence = confidence
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error learning sleep habits: ${e.message}", e)
            return null
        }
    }
    
    /**
     * Get time since midnight in milliseconds
     */
    private fun getTimeSinceMidnight(timestamp: Long): Long {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = timestamp
        }
        val hour = calendar.get(Calendar.HOUR_OF_DAY).toLong()
        val minute = calendar.get(Calendar.MINUTE).toLong()
        return (hour * 60 * 60 * 1000) + (minute * 60 * 1000)
    }
    
    /**
     * Calculate confidence based on data consistency
     * Higher confidence if times are more consistent
     */
    private fun calculateConfidence(
        entries: List<SleepEntry>,
        sleepTimes: List<Long>,
        wakeTimes: List<Long>
    ): Double {
        // Calculate standard deviation as a measure of consistency
        val sleepAvg = sleepTimes.average()
        val sleepVariance = sleepTimes.map { (it - sleepAvg).let { diff -> diff * diff } }.average()
        val sleepStdDev = kotlin.math.sqrt(sleepVariance)
        
        val wakeAvg = wakeTimes.average()
        val wakeVariance = wakeTimes.map { (it - wakeAvg).let { diff -> diff * diff } }.average()
        val wakeStdDev = kotlin.math.sqrt(wakeVariance)
        
        // Normalize: Lower stdDev = higher confidence
        // Using 2 hours (7,200,000 ms) as max acceptable deviation
        val maxStdDev = 7_200_000.0
        val sleepConfidence = (1.0 - (sleepStdDev / maxStdDev).coerceIn(0.0, 1.0))
        val wakeConfidence = (1.0 - (wakeStdDev / maxStdDev).coerceIn(0.0, 1.0))
        
        // Average of both confidences, weighted by data points
        val weightFactor = (entries.size.toDouble() / MIN_DATA_POINTS).coerceIn(0.0, 1.0)
        return ((sleepConfidence + wakeConfidence) / 2.0) * weightFactor
    }
    
    /**
     * Suggest optimal reminder times based on learned habits
     */
    fun suggestReminderTimes(habit: SleepHabit): Pair<Int, Int> {
        // Suggest sleep reminder 30 minutes before average sleep time
        val sleepReminderTime = habit.mostCommonSleepTime - (30 * 60 * 1000)
        val sleepHour = (sleepReminderTime / (60 * 60 * 1000)).toInt()
        val sleepMinute = ((sleepReminderTime % (60 * 60 * 1000)) / (60 * 1000)).toInt()
        
        return Pair(
            sleepHour.coerceIn(0, 23),
            sleepMinute.coerceIn(0, 59)
        )
    }
    
    /**
     * Get confidence level description
     */
    fun getConfidenceLevel(confidence: Double): String {
        return when {
            confidence >= 0.8 -> "High (very consistent patterns)"
            confidence >= 0.6 -> "Good (fairly consistent)"
            confidence >= 0.4 -> "Moderate (some variation)"
            else -> "Low (varying patterns)"
        }
    }
}

