package com.example.myloveapp.menstrual

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "menstrual_cycles")
data class MenstrualCycle(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val startDateIso: String, // ISO date string e.g. "2025-10-31"
    val endDateIso: String? = null,
    val flowLevel: Int = 0, // 0:none,1:light,2:medium,3:heavy
    val symptomsJson: String? = null,
    val mood: String? = null,
    val notes: String? = null,
    val createdAtIso: String = java.time.Instant.now().toString()
)


