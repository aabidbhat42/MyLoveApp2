package com.example.myloveapp.data.models

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Entity representing mood logged during a cycle
 */
@Entity(
    tableName = "moods",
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
data class Mood(
    @androidx.room.PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val cycleId: Long,
    val date: Long, // Timestamp in milliseconds
    val moodType: MoodType,
    val notes: String = "", // Optional notes
    val sleepHours: Float? = null, // Optional sleep data for ML
    val stressLevel: Int? = null // Optional stress level (1-5) for ML
)

/**
 * Enum for mood categories
 * These are used as ML model outputs for predictions
 */
enum class MoodType(val displayName: String) {
    HAPPY("Happy"),
    RELAXED("Relaxed"),
    ANXIOUS("Anxious"),
    LOW_ENERGY("Low Energy"),
    IRRITABLE("Irritable"),
    EMOTIONAL("Emotional"),
    CONFIDENT("Confident"),
    TIRED("Tired"),
    FOCUSED("Focused"),
    MELANCHOLY("Melancholy")
}

