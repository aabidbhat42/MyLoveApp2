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
    val intensity: Int // 1-5 scale (1=mild, 5=severe)
)

/**
 * Enum for symptom types
 */
enum class SymptomType(val displayName: String) {
    CRAMPS("Cramps"),
    HEADACHE("Headache"),
    BLOATING("Bloating"),
    FATIGUE("Fatigue"),
    MOOD_SWINGS("Mood Swings"),
    BACKACHE("Backache"),
    BREAST_TENDERNESS("Breast Tenderness"),
    NAUSEA("Nausea"),
    OTHER("Other")
}

