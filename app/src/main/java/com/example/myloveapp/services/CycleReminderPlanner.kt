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
            if (delay > 60_000) {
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
