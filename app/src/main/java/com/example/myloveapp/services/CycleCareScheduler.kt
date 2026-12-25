package com.example.myloveapp.services

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.myloveapp.workers.NotificationWorker
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Local reminders for an upcoming estimate and a daily log. Text can stay discreet. */
class CycleCareScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun reschedule(
        enabled: Boolean,
        discreet: Boolean,
        nextPeriod: LocalDate?,
        inPmsWindow: Boolean
    ) {
        workManager.cancelUniqueWork(PERIOD_WORK)
        workManager.cancelUniqueWork(LOG_WORK)
        if (!enabled) return

        val zone = ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)
        val logAt = now.toLocalDate().atTime(20, 0).atZone(zone).let { candidate ->
            if (candidate.isAfter(now)) candidate else candidate.plusDays(1)
        }
        enqueue(
            LOG_WORK,
            java.time.Duration.between(now, logAt).toMillis(),
            title = if (discreet) "Reminder" else "Cycle log",
            message = if (discreet) {
                "Open the app when you have a private moment."
            } else {
                "A short log today keeps your cycle history useful."
            }
        )

        val upcoming = nextPeriod?.minusDays(1)
        if (upcoming != null && !upcoming.isBefore(now.toLocalDate())) {
            val at = upcoming.atTime(9, 0).atZone(zone)
            val delay = java.time.Duration.between(now, at).toMillis()
            if (delay > 0) {
                enqueue(
                    PERIOD_WORK,
                    delay,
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

    private fun enqueue(name: String, delayMillis: Long, title: String, message: String) {
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delayMillis.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf("title" to title, "message" to message, "preference_id" to name))
            .addTag(name)
            .build()
        workManager.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }

    private companion object {
        const val PERIOD_WORK = "cycle_period_reminder"
        const val LOG_WORK = "cycle_log_reminder"
    }
}
