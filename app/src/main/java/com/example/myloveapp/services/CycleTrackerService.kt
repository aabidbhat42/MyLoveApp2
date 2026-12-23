package com.example.myloveapp.services

import android.util.Log
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CycleDisplay
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.getCyclePhase
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Calendar

/**
 * Service for cycle tracking and predictions
 * 
 * Features:
 * - Calculate current cycle day
 * - Predict next period date
 * - Determine cycle phase
 * - Calculate average cycle length
 */
class CycleTrackerService {
    
    companion object {
        private const val TAG = "CycleTrackerService"
    }
    
    /**
     * Calculate current cycle day based on cycle start date
     * @param cycleStartDate Timestamp in milliseconds
     * @return Current day in cycle (1-based), or null if invalid
     */
    fun getCurrentCycleDay(cycleStartDate: Long): Int? {
        val zone = ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val cycleStart = Instant.ofEpochMilli(cycleStartDate).atZone(zone).toLocalDate()
        val diffInDays = ChronoUnit.DAYS.between(cycleStart, today).toInt() + 1

        return diffInDays.takeIf { it > 0 }
    }
    
    /**
     * Predict next period start date based on average cycle length
     * @param currentCycle The current cycle
     * @param avgCycleLength Average cycle length from past cycles
     * @return Predicted next period start timestamp, or null if can't predict
     */
    fun predictNextPeriod(currentCycle: Cycle, avgCycleLength: Int = 28): Long? {
        try {
            val cycleStart = Calendar.getInstance().apply {
                timeInMillis = currentCycle.startDate
            }
            
            cycleStart.add(Calendar.DAY_OF_YEAR, avgCycleLength)
            
            return cycleStart.timeInMillis
        } catch (e: Exception) {
            Log.e(TAG, "Error predicting next period: ${e.message}")
            return null
        }
    }
    
    /**
     * Get cycle display information for current cycle
     * Includes phase, current day, and predictions
     */
    fun getCycleDisplay(currentCycle: Cycle, avgCycleLength: Int = 28): CycleDisplay? {
        val currentDay = getCurrentCycleDay(currentCycle.startDate) ?: return null
        val phase = getCyclePhase(currentDay)
        val nextPeriod = predictNextPeriod(currentCycle, avgCycleLength)
        
        return CycleDisplay(
            cycle = currentCycle,
            currentDay = currentDay,
            phase = phase,
            nextPeriodPrediction = nextPeriod
        )
    }
    
    /**
     * Calculate average cycle length from list of cycles
     * @param cycles List of past cycles
     * @return Average length in days, or default 28 if insufficient data
     */
    fun calculateAverageCycleLength(cycles: List<Cycle>): Int {
        if (cycles.size < 2) {
            return 28 // Default cycle length
        }
        
        val lengths = mutableListOf<Int>()
        val zone = ZoneId.systemDefault()
        val orderedCycles = cycles.sortedBy { it.startDate }

        // Cycle length is the interval between consecutive period start dates,
        // not the duration of bleeding. Sort chronologically because the DAO
        // returns history newest-first.
        for (i in 1 until orderedCycles.size) {
            val previousStart = Instant.ofEpochMilli(orderedCycles[i - 1].startDate)
                .atZone(zone).toLocalDate()
            val currentStart = Instant.ofEpochMilli(orderedCycles[i].startDate)
                .atZone(zone).toLocalDate()
            val daysBetween = ChronoUnit.DAYS.between(previousStart, currentStart).toInt()

            if (daysBetween in 1..44) {
                lengths.add(daysBetween)
            }
        }
        
        return if (lengths.isNotEmpty()) {
            (lengths.sum().toDouble() / lengths.size).toInt()
        } else {
            28 // Default if no valid cycles
        }
    }
    
    /**
     * Check if a date falls within a cycle
     */
    fun isDateInCycle(date: Long, cycle: Cycle): Boolean {
        val checkDate = Calendar.getInstance().apply {
            timeInMillis = date
        }
        val cycleStart = Calendar.getInstance().apply {
            timeInMillis = cycle.startDate
        }
        
        // Check if date is after cycle start
        if (checkDate.before(cycleStart)) {
            return false
        }
        
        // If cycle has ended, check if date is before end
        if (cycle.endDate != null) {
            val cycleEnd = Calendar.getInstance().apply {
                timeInMillis = cycle.endDate
            }
            if (checkDate.after(cycleEnd)) {
                return false
            }
        }
        
        return true
    }
    
    /**
     * Get cycle for a specific date
     */
    fun getCycleForDate(date: Long, cycles: List<Cycle>): Cycle? {
        return cycles.find { isDateInCycle(date, it) }
    }
}

