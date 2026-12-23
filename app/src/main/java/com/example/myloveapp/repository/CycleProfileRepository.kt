package com.example.myloveapp.repository

import android.content.Context

data class CycleTrackingProfile(
    val typicalCycleLength: Int?,
    val typicalBleedingDays: Int?,
    val setupComplete: Boolean
)

/** Stores the user's cycle baseline in private app preferences. */
class CycleProfileRepository(context: Context) {
    private val preferences = context.getSharedPreferences(
        "cycle_tracking_profile",
        Context.MODE_PRIVATE
    )

    fun getProfile(): CycleTrackingProfile {
        val cycleLength = preferences.getInt(KEY_CYCLE_LENGTH, 0).takeIf { it in 10..90 }
        val bleedingDays = preferences.getInt(KEY_BLEEDING_DAYS, 0).takeIf { it in 1..15 }
        return CycleTrackingProfile(
            typicalCycleLength = cycleLength,
            typicalBleedingDays = bleedingDays,
            setupComplete = preferences.getBoolean(KEY_SETUP_COMPLETE, false)
        )
    }

    fun saveBaseline(cycleLength: Int, bleedingDays: Int) {
        require(cycleLength in 10..90)
        require(bleedingDays in 1..15)
        preferences.edit()
            .putInt(KEY_CYCLE_LENGTH, cycleLength)
            .putInt(KEY_BLEEDING_DAYS, bleedingDays)
            .putBoolean(KEY_SETUP_COMPLETE, true)
            .apply()
    }

    private companion object {
        const val KEY_CYCLE_LENGTH = "typical_cycle_length"
        const val KEY_BLEEDING_DAYS = "typical_bleeding_days"
        const val KEY_SETUP_COMPLETE = "setup_complete"
    }
}
