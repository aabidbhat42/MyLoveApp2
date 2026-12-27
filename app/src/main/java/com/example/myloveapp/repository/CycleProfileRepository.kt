package com.example.myloveapp.repository

import android.content.Context
import com.example.myloveapp.services.CyclePinGuard
import com.example.myloveapp.services.PinStatus

data class CycleTrackingProfile(
    val typicalCycleLength: Int?,
    val typicalBleedingDays: Int?,
    val setupComplete: Boolean,
    val remindersEnabled: Boolean,
    val discreetReminders: Boolean,
    val pinEnabled: Boolean
)

/** Stores the user's cycle baseline in private app preferences. The PIN does not encrypt those records. */
class CycleProfileRepository(
    context: Context,
    private val pinGuard: CyclePinGuard = CyclePinGuard()
) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(
        "cycle_tracking_profile",
        Context.MODE_PRIVATE
    )

    fun applicationContext(): Context = appContext

    fun getProfile(): CycleTrackingProfile {
        val cycleLength = preferences.getInt(KEY_CYCLE_LENGTH, 0).takeIf { it in 10..90 }
        val bleedingDays = preferences.getInt(KEY_BLEEDING_DAYS, 0).takeIf { it in 1..15 }
        return CycleTrackingProfile(
            typicalCycleLength = cycleLength,
            typicalBleedingDays = bleedingDays,
            setupComplete = preferences.getBoolean(KEY_SETUP_COMPLETE, false),
            remindersEnabled = preferences.getBoolean(KEY_REMINDERS, false),
            discreetReminders = preferences.getBoolean(KEY_DISCREET, true),
            pinEnabled = storedPinRecord() != null
        )
    }

    fun saveBaseline(cycleLength: Int, bleedingDays: Int): Boolean {
        require(cycleLength in 10..90)
        require(bleedingDays in 1..15)
        return preferences.edit()
            .putInt(KEY_CYCLE_LENGTH, cycleLength)
            .putInt(KEY_BLEEDING_DAYS, bleedingDays)
            .putBoolean(KEY_SETUP_COMPLETE, true)
            .commit()
    }

    fun setReminders(enabled: Boolean, discreet: Boolean) {
        preferences.edit()
            .putBoolean(KEY_REMINDERS, enabled)
            .putBoolean(KEY_DISCREET, discreet)
            .commit()
    }

    fun setPin(pin: String) {
        preferences.edit()
            .putString(KEY_PIN, pinGuard.createRecord(pin))
            .putInt(KEY_PIN_FAILURES, 0)
            .putLong(KEY_PIN_LOCKED_UNTIL, 0L)
            .apply()
    }

    fun clearPin() {
        preferences.edit()
            .remove(KEY_PIN)
            .remove(LEGACY_PIN)
            .remove(KEY_PIN_FAILURES)
            .remove(KEY_PIN_LOCKED_UNTIL)
            .apply()
    }

    fun checkPin(pin: String): PinStatus {
        val status = pinGuard.verify(
            pin = pin,
            record = storedPinRecord(),
            failures = preferences.getInt(KEY_PIN_FAILURES, 0),
            lockedUntilEpochMillis = preferences.getLong(KEY_PIN_LOCKED_UNTIL, 0L)
        )
        val editor = preferences.edit()
            .putInt(KEY_PIN_FAILURES, status.failures)
            .putLong(KEY_PIN_LOCKED_UNTIL, status.lockedUntilEpochMillis)
            .remove(LEGACY_PIN)
        if (status.record != null) editor.putString(KEY_PIN, status.record)
        editor.apply()
        return status
    }

    private fun storedPinRecord(): String? =
        preferences.getString(KEY_PIN, null) ?: preferences.getString(LEGACY_PIN, null)

    private companion object {
        const val KEY_CYCLE_LENGTH = "typical_cycle_length"
        const val KEY_BLEEDING_DAYS = "typical_bleeding_days"
        const val KEY_SETUP_COMPLETE = "setup_complete"
        const val KEY_REMINDERS = "cycle_reminders_enabled"
        const val KEY_DISCREET = "cycle_reminders_discreet"
        const val KEY_PIN = "cycle_pin_record"
        const val LEGACY_PIN = "cycle_pin_sha256"
        const val KEY_PIN_FAILURES = "cycle_pin_failures"
        const val KEY_PIN_LOCKED_UNTIL = "cycle_pin_locked_until"
    }
}