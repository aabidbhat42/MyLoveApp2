package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Canonical cycle record. Legacy fields are retained so records imported from
 * the former menstrual_db keep their original flow, symptom JSON, mood and notes.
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
    val avgLength: Int = 28,
    val flowLevel: Int = 0,
    val legacySymptomsJson: String? = null,
    val legacyMood: String? = null,
    val legacyNotes: String? = null,
    val legacyCreatedAtIso: String? = null,
    val legacyMenstrualId: Int? = null
)

/** Helper data class for displaying cycle information. */
data class CycleDisplay(
    val cycle: Cycle,
    val currentDay: Int,
    val phase: CyclePhase,
    val nextPeriodPrediction: Long?
)

enum class CyclePhase {
    MENSTRUAL, FOLLICULAR, OVULATION, LUTEAL
}

fun getCyclePhase(day: Int): CyclePhase = when (day) {
    in 1..5 -> CyclePhase.MENSTRUAL
    in 6..13 -> CyclePhase.FOLLICULAR
    in 14..16 -> CyclePhase.OVULATION
    else -> CyclePhase.LUTEAL
}

fun CyclePhase.getDisplayName(): String = when (this) {
    CyclePhase.MENSTRUAL -> "Menstrual"
    CyclePhase.FOLLICULAR -> "Follicular"
    CyclePhase.OVULATION -> "Ovulation"
    CyclePhase.LUTEAL -> "Luteal"
}

fun CyclePhase.getDescription(): String = when (this) {
    CyclePhase.MENSTRUAL -> "Rest and self-care time"
    CyclePhase.FOLLICULAR -> "Energy building phase"
    CyclePhase.OVULATION -> "Peak energy and fertility"
    CyclePhase.LUTEAL -> "Preparation phase"
}
