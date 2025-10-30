package com.example.myloveapp.menstrual
data class CycleEntry(
    val day: Int,
    val mood: String,
    val symptoms: String
)

class MenstrualCycleRepository {
    fun getSampleCycleEntries(): List<CycleEntry> {
        return listOf(
            CycleEntry(1, "Irritable", "Cramps"),
            CycleEntry(2, "Calm", "Mild pain"),
            CycleEntry(3, "Energetic", "None"),
            CycleEntry(4, "Tired", "Fatigue")
        )
    }
}
