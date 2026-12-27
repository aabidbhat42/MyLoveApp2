package com.example.myloveapp.services

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

data class PlannedReminder(
    val workName: String,
    val delayMillis: Long,
    val title: String,
    val message: String
)

const val CYCLE_PERIOD_REMINDER = "cycle_period_reminder"
const val CYCLE_LOG_REMINDER = "cycle_log_reminder"

/** Wall-clock plan for cycle reminders. Empty when reminders or notification permission are off. */
fun planCycleReminders(
    now: ZonedDateTime,
    enabled: Boolean,
    discreet: Boolean,
    notificationsAllowed: Boolean,
    nextPeriod: LocalDate?,
    inPmsWindow: Boolean
): List<PlannedReminder> {
    if (!enabled || !notificationsAllowed) return emptyList()
    val planned = mutableListOf<PlannedReminder>()
    val logAt = now.toLocalDate().atTime(20, 0).atZone(now.zone).let { candidate ->
        if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
    }
    val logCopy = cycleReminderCopy(discreet, CYCLE_LOG_REMINDER, inPmsWindow)
    planned += PlannedReminder(
        workName = CYCLE_LOG_REMINDER,
        delayMillis = Duration.between(now, logAt).toMillis().coerceAtLeast(0),
        title = logCopy.first,
        message = logCopy.second
    )
    if (nextPeriod != null && now.toLocalDate().isBefore(nextPeriod)) {
        val remindOn = nextPeriod.minusDays(1)
        if (!now.toLocalDate().isAfter(remindOn)) {
            val at = remindOn.atTime(9, 0).atZone(now.zone)
            val delay = Duration.between(now, at).toMillis()
            if (delay > 0) {
                val periodCopy = cycleReminderCopy(discreet, CYCLE_PERIOD_REMINDER, inPmsWindow)
                planned += PlannedReminder(
                    workName = CYCLE_PERIOD_REMINDER,
                    delayMillis = delay,
                    title = periodCopy.first,
                    message = periodCopy.second
                )
            }
        }
    }
    return planned
}

const val EXTRA_OPEN_CYCLE = "com.example.myloveapp.OPEN_CYCLE"
const val CYCLE_REMINDER_CHANNEL_ID = "cycle_care_reminders"
const val CYCLE_REMINDER_ELAPSED_KEY = "cycle_reminder_elapsed"
const val CYCLE_LOG_NOTIFICATION_ID = 7101
const val CYCLE_PERIOD_NOTIFICATION_ID = 7102
const val CYCLE_REMINDER_CONTENT_REQUEST = 41021

/**
 * A clock change can make WorkManager run a job whose real-time delay has not elapsed.
 * Notification permission and the reminder switch are checked again at delivery.
 * A missing elapsed stamp (older queued work) is still delivered when reminders are allowed.
 */
fun shouldDeliverScheduledReminder(
    nowElapsedRealtime: Long,
    scheduledElapsedRealtime: Long,
    remindersEnabled: Boolean,
    notificationsAllowed: Boolean
): Boolean {
    if (!remindersEnabled || !notificationsAllowed) return false
    if (scheduledElapsedRealtime > 0 && nowElapsedRealtime + 60_000 < scheduledElapsedRealtime) return false
    return true
}

fun cycleReminderNotificationId(workName: String): Int = when (workName) {
    CYCLE_LOG_REMINDER -> CYCLE_LOG_NOTIFICATION_ID
    else -> CYCLE_PERIOD_NOTIFICATION_ID
}

fun cycleReminderLockScreenText(): Pair<String, String> =
    "Reminder" to "Open the app when you have a private moment."

/**
 * Text to show if this reminder is due in the current local window.
 * Null means the saved work must not be posted: the local date has moved,
 * or the reminder is still in the future. Future work stays scheduled separately.
 */
fun cycleReminderDueNow(
    now: ZonedDateTime,
    enabled: Boolean,
    discreet: Boolean,
    notificationsAllowed: Boolean,
    nextPeriod: LocalDate?,
    inPmsWindow: Boolean,
    workName: String
): PlannedReminder? {
    if (!enabled || !notificationsAllowed) return null
    val copy = cycleReminderCopy(discreet, workName, inPmsWindow)
    return when (workName) {
        CYCLE_LOG_REMINDER -> {
            val evening = now.toLocalDate().atTime(20, 0).atZone(now.zone)
            if (now.isBefore(evening)) null
            else PlannedReminder(workName, 0L, copy.first, copy.second)
        }
        CYCLE_PERIOD_REMINDER -> {
            if (nextPeriod == null) return null
            val remindOn = nextPeriod.minusDays(1)
            if (now.toLocalDate() != remindOn) return null
            val morning = remindOn.atTime(9, 0).atZone(now.zone)
            val evening = remindOn.atTime(20, 0).atZone(now.zone)
            if (now.isBefore(morning) || !now.isBefore(evening)) null
            else PlannedReminder(workName, 0L, copy.first, copy.second)
        }
        else -> null
    }
}

private fun cycleReminderCopy(
    discreet: Boolean,
    workName: String,
    inPmsWindow: Boolean
): Pair<String, String> {
    if (workName == CYCLE_LOG_REMINDER) {
        return if (discreet) {
            "Reminder" to "Open the app when you have a private moment."
        } else {
            "Cycle log" to "A short log today keeps your cycle history useful."
        }
    }
    return if (discreet) {
        "Reminder" to "You have a private reminder waiting in the app."
    } else if (inPmsWindow) {
        "Cycle estimate" to "The days before a period are a common time to notice changes. This is an estimate, not a diagnosis."
    } else {
        "Cycle estimate" to "Your estimated period is tomorrow. Timing can vary."
    }
}
