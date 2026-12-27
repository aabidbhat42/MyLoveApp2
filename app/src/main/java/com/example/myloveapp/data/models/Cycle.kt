package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Canonical cycle record. Legacy fields are retained so records imported from
 * the former menstrual_db keep their original flow, symptom JSON, mood and notes.
 * avgLength is historical metadata; 0 means no estimate was known at creation.
 */
@Entity(
    tableName = "cycles",
    indices = [Index(value = ["legacyMenstrualId"], unique = true)]
)
data class Cycle(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val startDate: Long,
    val endDate: Long?,
    val avgLength: Int = 0,
    val flowLevel: Int = 0,
    val legacySymptomsJson: String? = null,
    val legacyMood: String? = null,
    val legacyNotes: String? = null,
    val legacyCreatedAtIso: String? = null,
    val legacyMenstrualId: Int? = null
)

/** Helper data class for displaying observed day and optional estimates. */
data class CycleDisplay(
    val cycle: Cycle,
    val currentDay: Int,
    val phase: CyclePhase?,
    val nextPeriodPrediction: Long?,
    val isEstimatedPeriodOverdue: Boolean = false
)

enum class CyclePhase {
    MENSTRUAL, FOLLICULAR, OVULATION, LUTEAL
}

/**
 * Phase ranges are approximate. Calendar dates alone cannot confirm ovulation.
 * The mid-cycle estimate spans the usual 10–16 days before the next expected period.
 */
fun getCyclePhase(
    day: Int,
    cycleLength: Int?,
    bleedingDays: Int?
): CyclePhase? {
    if (day < 1 || cycleLength == null || bleedingDays == null) return null
    if (cycleLength !in 10..90 || bleedingDays !in 1..15) return null
    if (day > cycleLength) return null
    if (day <= bleedingDays) return CyclePhase.MENSTRUAL

    val estimatedWindowStart = maxOf(bleedingDays + 1, cycleLength - 15)
    val estimatedWindowEnd = maxOf(estimatedWindowStart, cycleLength - 9)
    return when {
        day in estimatedWindowStart..estimatedWindowEnd -> CyclePhase.OVULATION
        day < estimatedWindowStart -> CyclePhase.FOLLICULAR
        else -> CyclePhase.LUTEAL
    }
}

fun CyclePhase.getDisplayName(): String = when (this) {
    CyclePhase.MENSTRUAL -> "Menstrual"
    CyclePhase.FOLLICULAR -> "Follicular"
    CyclePhase.OVULATION -> "Mid-cycle estimate"
    CyclePhase.LUTEAL -> "Luteal"
}

fun CyclePhase.getDescription(): String = when (this) {
    CyclePhase.MENSTRUAL -> "Your recorded or usual bleeding days."
    CyclePhase.FOLLICULAR -> "An approximate phase based on your usual cycle length."
    CyclePhase.OVULATION -> "Approximate timing from your cycle history; this cannot confirm ovulation."
    CyclePhase.LUTEAL -> "An approximate phase before your next estimated period."
}
