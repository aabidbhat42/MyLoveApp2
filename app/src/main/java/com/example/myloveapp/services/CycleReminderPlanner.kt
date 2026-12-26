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
    planned += PlannedReminder(
        workName = CYCLE_LOG_REMINDER,
        delayMillis = Duration.between(now, logAt).toMillis().coerceAtLeast(0),
        title = if (discreet) "Reminder" else "Cycle log",
        message = if (discreet) {
            "Open the app when you have a private moment."
        } else {
            "A short log today keeps your cycle history useful."
        }
    )
    if (nextPeriod != null && now.toLocalDate().isBefore(nextPeriod)) {
        val remindOn = nextPeriod.minusDays(1)
        if (!now.toLocalDate().isAfter(remindOn)) {
            val at = remindOn.atTime(9, 0).atZone(now.zone)
            val delay = Duration.between(now, at).toMillis()
            if (delay > 0) {
                planned += PlannedReminder(
                    workName = CYCLE_PERIOD_REMINDER,
                    delayMillis = delay,
                    title = if (discreet) "Reminder" else "Cycle estimate",
                    message = if (discreet) {
                        "You have a private reminder waiting in the app."
                    } else if (inPmsWindow) {
                        "The days before a period are a common time to notice changes. This is an estimate, not a diagnosis."
                    } else {
                        "Your estimated period is tomorrow. Timing can vary."
                    }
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
