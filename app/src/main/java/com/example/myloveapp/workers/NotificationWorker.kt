package com.example.myloveapp.workers

import android.content.Context
import android.os.SystemClock
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.services.CYCLE_LOG_REMINDER
import com.example.myloveapp.services.CYCLE_PERIOD_REMINDER
import com.example.myloveapp.services.CYCLE_REMINDER_ELAPSED_KEY
import com.example.myloveapp.services.CycleCareScheduler
import com.example.myloveapp.services.NotificationService
import com.example.myloveapp.services.cycleReminderNotificationId
import com.example.myloveapp.services.shouldDeliverScheduledReminder

/**
 * Worker to show scheduled notifications
 */
class NotificationWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    
    override fun doWork(): Result {
        return try {
            val preferenceId = inputData.getString("preference_id")
            val title = inputData.getString("title") ?: "My Love"
            val message = inputData.getString("message") ?: "Reminder"
            if (preferenceId == CYCLE_LOG_REMINDER || preferenceId == CYCLE_PERIOD_REMINDER) {
                deliverCycleReminder(preferenceId)
            } else {
                NotificationService(applicationContext).showNotification(title, message)
            }
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }

    private fun deliverCycleReminder(preferenceId: String) {
        val scheduler = CycleCareScheduler(applicationContext)
        val profile = CycleProfileRepository(applicationContext).getProfile()
        val deliver = shouldDeliverScheduledReminder(
            nowElapsedRealtime = SystemClock.elapsedRealtime(),
            scheduledElapsedRealtime = inputData.getLong(CYCLE_REMINDER_ELAPSED_KEY, 0L),
            remindersEnabled = profile.remindersEnabled,
            notificationsAllowed = scheduler.notificationsAllowed()
        )
        val current = if (deliver) scheduler.reminderDueNow(preferenceId) else null
        if (current == null) {
            scheduler.refreshFromStoredRecords()
            return
        }
        NotificationService(applicationContext).showCycleCareNotification(
            current.title,
            current.message,
            cycleReminderNotificationId(preferenceId)
        )
        if (preferenceId == CYCLE_LOG_REMINDER) {
            scheduler.scheduleFollowingLogReminder()
        }
    }
}

