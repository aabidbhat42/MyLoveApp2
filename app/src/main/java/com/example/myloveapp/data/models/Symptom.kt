package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Entity representing symptoms logged during a cycle
 */
@Entity(
    tableName = "symptoms",
    foreignKeys = [
        ForeignKey(
            entity = Cycle::class,
            parentColumns = ["id"],
            childColumns = ["cycleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["cycleId"])]
)
data class Symptom(
    @androidx.room.PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cycleId: Long,
    val date: Long, // Timestamp in milliseconds
    val symptomType: SymptomType,
    val intensity: Int, // 1-5 scale (1=mild, 5=severe)
    val customLabel: String? = null
)

/**
 * Enum for symptom types
 */
enum class SymptomType(val displayName: String, val pmsRelated: Boolean = false) {
    CRAMPS("Cramps", true),
    HEADACHE("Headache", true),
    BLOATING("Bloating", true),
    FATIGUE("Fatigue", true),
    MOOD_SWINGS("Mood swings", true),
    BACKACHE("Back pain", true),
    BREAST_TENDERNESS("Breast tenderness", true),
    NAUSEA("Nausea"),
    OTHER("Something else"),
    ACNE("Acne", true),
    SPOTTING("Spotting"),
    CRAVINGS("Cravings", true),
    INSOMNIA("Trouble sleeping", true),
    PELVIC_PAIN("Pelvic pain"),
    DISCHARGE("Discharge"),
    APPETITE("Appetite changes"),
    ENERGY("Energy")
}

