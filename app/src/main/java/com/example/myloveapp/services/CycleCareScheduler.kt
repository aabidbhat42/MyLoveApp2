package com.example.myloveapp.services

import android.app.NotificationManager
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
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
    private val notifications = NotificationManagerCompat.from(appContext)
    private val notificationManager = appContext.getSystemService(NotificationManager::class.java)

    private val gate = Any()

    fun notificationsAllowed(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return notifications.areNotificationsEnabled()
    }

    fun reschedule(
        enabled: Boolean,
        discreet: Boolean,
        nextPeriod: LocalDate?,
        inPmsWindow: Boolean,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        notificationsAllowed: Boolean = notificationsAllowed(),
        elapsedRealtime: Long = SystemClock.elapsedRealtime()
    ) = synchronized(gate) {
        val planned = planCycleReminders(
            now = now,
            enabled = enabled,
            discreet = discreet,
            notificationsAllowed = notificationsAllowed,
            nextPeriod = nextPeriod,
            inPmsWindow = inPmsWindow
        )
        listOf(CYCLE_LOG_REMINDER, CYCLE_PERIOD_REMINDER).forEach { workName ->
            if (planned.none { it.workName == workName }) {
                // A reminder that is already due has no future delay. Cancelling its
                // one-shot must not also remove the notification that is still valid.
                workManager.cancelUniqueWork(workName)
            }
        }
        planned.forEach { reminder ->
            enqueue(reminder, elapsedRealtime, ExistingWorkPolicy.REPLACE)
        }
        val activeIds = try {
            notificationManager.activeNotifications.map { it.id }.toSet()
        } catch (error: RuntimeException) {
            android.util.Log.e("CycleReminder", "Could not read active reminders", error)
            emptySet()
        }
        listOf(CYCLE_LOG_REMINDER, CYCLE_PERIOD_REMINDER).forEach { workName ->
            val due = cycleReminderDueNow(
                now, enabled, discreet, notificationsAllowed, nextPeriod, inPmsWindow, workName
            )
            val notificationId = cycleReminderNotificationId(workName)
            try {
                if (due == null) {
                    notificationManager.cancel(notificationId)
                } else if (notificationId in activeIds) {
                    NotificationService(appContext).showCycleCareNotification(
                        due.title,
                        due.message,
                        notificationId
                    )
                }
            } catch (error: RuntimeException) {
                android.util.Log.e("CycleReminder", "Could not update reminder $notificationId", error)
            }
        }
    }

    fun refreshFromStoredRecords(now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())) =
        synchronized(gate) {
            val profile = CycleProfileRepository(appContext).getProfile()
            val prediction = storedPrediction(now.toLocalDate())
            reschedule(
                profile.remindersEnabled,
                profile.discreetReminders,
                prediction.nextPeriod,
                prediction.inPmsWindow,
                now
            )
        }

    /** Fresh copy for a reminder that is due now, or null when the saved text must not be shown. */
    fun reminderDueNow(
        workName: String,
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault()),
        notificationsAllowed: Boolean = notificationsAllowed()
    ): PlannedReminder? {
        val profile = CycleProfileRepository(appContext).getProfile()
        val prediction = storedPrediction(now.toLocalDate())
        return cycleReminderDueNow(
            now = now,
            enabled = profile.remindersEnabled,
            discreet = profile.discreetReminders,
            notificationsAllowed = notificationsAllowed,
            nextPeriod = prediction.nextPeriod,
            inPmsWindow = prediction.inPmsWindow,
            workName = workName
        )
    }

    private data class StoredPrediction(val nextPeriod: LocalDate?, val inPmsWindow: Boolean)

    private fun storedPrediction(today: LocalDate): StoredPrediction {
        val profile = CycleProfileRepository(appContext).getProfile()
        val cycles = runBlocking { CycleDatabase.getDatabase(appContext).cycleDao().getAllCyclesList() }
        val service = CycleTrackerService()
        val length = service.estimateCycleLength(cycles, profile.typicalCycleLength)
        val current = cycles.maxByOrNull { it.startDate }
        val next = current?.let { service.predictNextPeriod(it, length) }?.let(service::utcCalendarDate)
        val inPmsWindow = current?.let { service.isInPmsWindow(it.startDate, length, today) } == true
        return StoredPrediction(next, inPmsWindow)
    }

    /**
     * Queues the next evening log after the current one finishes.
     * Keeps an already queued future run instead of chaining a second one.
     */
    fun scheduleFollowingLogReminder(
        elapsedRealtime: Long = SystemClock.elapsedRealtime(),
        notificationsAllowed: Boolean = notificationsAllowed()
    ) = synchronized(gate) {
        val profile = CycleProfileRepository(appContext).getProfile()
        val now = ZonedDateTime.now(ZoneId.systemDefault())
        val next = planCycleReminders(
            now = now,
            enabled = profile.remindersEnabled,
            discreet = profile.discreetReminders,
            notificationsAllowed = notificationsAllowed,
            nextPeriod = null,
            inPmsWindow = false
        ).firstOrNull { it.workName == CYCLE_LOG_REMINDER }
        if (next == null || next.delayMillis <= 0L) {
            workManager.cancelUniqueWork(CYCLE_LOG_REMINDER)
            notificationManager.cancel(CYCLE_LOG_NOTIFICATION_ID)
            return
        }
        val existing = workManager.getWorkInfosForUniqueWork(CYCLE_LOG_REMINDER).get()
        val alreadyQueued = existing.any {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED
        }
        if (alreadyQueued) return
        enqueue(next, elapsedRealtime, ExistingWorkPolicy.APPEND_OR_REPLACE)
    }

    private fun enqueue(
        reminder: PlannedReminder,
        elapsedRealtime: Long,
        policy: ExistingWorkPolicy
    ) {
        val request = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(reminder.delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    "title" to reminder.title,
                    "message" to reminder.message,
                    "preference_id" to reminder.workName,
                    CYCLE_REMINDER_ELAPSED_KEY to elapsedRealtime + reminder.delayMillis
                )
            )
            .addTag(reminder.workName)
            .build()
        workManager.enqueueUniqueWork(reminder.workName, policy, request)
    }
}