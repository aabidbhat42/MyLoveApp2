package com.example.myloveapp.services

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.workers.NotificationWorker
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Local reminders for an upcoming estimate and a daily log. Text can stay discreet. */
class CycleCareScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val workManager = WorkManager.getInstance(appContext)

    fun notificationsAllowed(): Boolean =
        NotificationManagerCompat.from(appContext).areNotificationsEnabled()

    fun reschedule(
        enabled: Boolean,
        discreet: Boolean,
        nextPeriod: LocalDate?,
        inPmsWindow: Boolean,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ) {
        workManager.cancelUniqueWork(CYCLE_PERIOD_REMINDER)
        workManager.cancelUniqueWork(CYCLE_LOG_REMINDER)
        planCycleReminders(
            now = now,
            enabled = enabled,
            discreet = discreet,
            notificationsAllowed = notificationsAllowed(),
            nextPeriod = nextPeriod,
            inPmsWindow = inPmsWindow
        ).forEach { reminder ->
            val request = OneTimeWorkRequestBuilder<NotificationWorker>()
                .setInitialDelay(reminder.delayMillis, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        "title" to reminder.title,
                        "message" to reminder.message,
                        "preference_id" to reminder.workName
                    )
                )
                .addTag(reminder.workName)
                .build()
            workManager.enqueueUniqueWork(reminder.workName, ExistingWorkPolicy.REPLACE, request)
        }
    }

    fun refreshFromStoredRecords() {
        val profile = CycleProfileRepository(appContext).getProfile()
        val cycles = runBlocking { CycleDatabase.getDatabase(appContext).cycleDao().getAllCyclesList() }
        val service = CycleTrackerService()
        val length = service.estimateCycleLength(cycles, profile.typicalCycleLength)
        val current = cycles.maxByOrNull { it.startDate }
        val next = current?.let { service.predictNextPeriod(it, length) }?.let(service::utcCalendarDate)
        val inPmsWindow = current?.let {
            service.isInPmsWindow(it.startDate, length, LocalDate.now(ZoneId.systemDefault()))
        } == true
        reschedule(profile.remindersEnabled, profile.discreetReminders, next, inPmsWindow)
    }

    /** Queues the next evening log without replacing the reminder that is currently running. */
    fun scheduleFollowingLogReminder() {
        val profile = CycleProfileRepository(appContext).getProfile()
        val next = planCycleReminders(
            now = ZonedDateTime.now(ZoneId.systemDefault()),
            enabled = profile.remindersEnabled,
            discreet = profile.discreetReminders,
            notificationsAllowed = notificationsAllowed(),
            nextPeriod = null,
            inPmsWindow = false
        ).singleOrNull() ?: return
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(next.delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    "title" to next.title,
                    "message" to next.message,
                    "preference_id" to next.workName
                )
            )
            .addTag(next.workName)
            .build()
        workManager.enqueueUniqueWork(next.workName, ExistingWorkPolicy.APPEND, request)
    }
}