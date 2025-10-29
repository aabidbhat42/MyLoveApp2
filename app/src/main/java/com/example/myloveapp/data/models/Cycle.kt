package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.Date

/**
 * Entity representing a menstrual cycle
 * Stores start date, end date, and calculated average length
 */
@Entity(tableName = "cycles")
data class Cycle(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val startDate: Long, // Timestamp in milliseconds
    val endDate: Long?, // Nullable - period may still be ongoing
    val avgLength: Int = 28 // Average cycle length in days
)

/**
 * Helper data class for displaying cycle information
 */
data class CycleDisplay(
    val cycle: Cycle,
    val currentDay: Int, // Current day in cycle (1-based)
    val phase: CyclePhase,
    val nextPeriodPrediction: Long? // Predicted next period start date (timestamp)
)

/**
 * Enum for cycle phases
 */
enum class CyclePhase {
    MENSTRUAL,      // Days 1-5 (period)
    FOLLICULAR,     // Days 6-13
    OVULATION,      // Days 14-16
    LUTEAL          // Days 17-28+
}

/**
 * Get cycle phase based on cycle day
 */
fun getCyclePhase(day: Int): CyclePhase {
    return when (day) {
        in 1..5 -> CyclePhase.MENSTRUAL
        in 6..13 -> CyclePhase.FOLLICULAR
        in 14..16 -> CyclePhase.OVULATION
        else -> CyclePhase.LUTEAL
    }
}

/**
 * Get display name for cycle phase
 */
fun CyclePhase.getDisplayName(): String {
    return when (this) {
        CyclePhase.MENSTRUAL -> "Menstrual"
        CyclePhase.FOLLICULAR -> "Follicular"
        CyclePhase.OVULATION -> "Ovulation"
        CyclePhase.LUTEAL -> "Luteal"
    }
}

/**
 * Get description/characteristics for cycle phase
 */
fun CyclePhase.getDescription(): String {
    return when (this) {
        CyclePhase.MENSTRUAL -> "Rest and self-care time"
        CyclePhase.FOLLICULAR -> "Energy building phase"
        CyclePhase.OVULATION -> "Peak energy and fertility"
        CyclePhase.LUTEAL -> "Preparation phase"
    }
}

