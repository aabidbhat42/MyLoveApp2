import android.content.Context
import java.security.MessageDigest

data class CycleTrackingProfile(
    val typicalCycleLength: Int?,
    val typicalBleedingDays: Int?,
    val setupComplete: Boolean,
    val remindersEnabled: Boolean,
    val discreetReminders: Boolean,
    val pinEnabled: Boolean
)

/** Stores the user's cycle baseline in private app preferences. */
class CycleProfileRepository(context: Context) {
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
            pinEnabled = preferences.getString(KEY_PIN, null) != null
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

    fun setReminders(enabled: Boolean, discreet: Boolean) {
        preferences.edit()
            .putBoolean(KEY_REMINDERS, enabled)
            .putBoolean(KEY_DISCREET, discreet)
            .apply()
    }

    fun setPin(pin: String) {
        require(pin.length in 4..6 && pin.all { it.isDigit() })
        preferences.edit().putString(KEY_PIN, sha256(pin)).apply()
    }

    fun clearPin() {
        preferences.edit().remove(KEY_PIN).apply()
    }

    fun checkPin(pin: String): Boolean {
        val stored = preferences.getString(KEY_PIN, null) ?: return false
        return stored == sha256(pin)
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val KEY_CYCLE_LENGTH = "typical_cycle_length"
        const val KEY_BLEEDING_DAYS = "typical_bleeding_days"
        const val KEY_SETUP_COMPLETE = "setup_complete"
        const val KEY_REMINDERS = "cycle_reminders_enabled"
        const val KEY_DISCREET = "cycle_reminders_discreet"
        const val KEY_PIN = "cycle_pin_sha256"
    }
}