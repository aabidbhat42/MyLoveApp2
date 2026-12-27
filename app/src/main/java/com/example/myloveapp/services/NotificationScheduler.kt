package com.example.myloveapp.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.*
import com.example.myloveapp.models.NotificationPreference
import com.example.myloveapp.workers.NotificationWorker
import com.example.myloveapp.workers.PrayerScheduleRefreshWorker
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Service for scheduling notifications
 */
class NotificationScheduler(private val context: Context) {
    
    companion object {
        private const val TAG = "NotificationScheduler"
        private const val WORK_NAME_PREFIX = "notification_"
    }
    
    private val workManager = WorkManager.getInstance(context)
    
    /**
     * Schedule a notification based on preference
     */
    fun scheduleNotification(preference: NotificationPreference) {
        if (!preference.enabled) {
            cancelNotification(preference.id)
            return
        }
        
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, preference.hour)
            set(Calendar.MINUTE, preference.minute)
            set(Calendar.SECOND, 0)
            
            // If time has passed today, schedule for tomorrow
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        
        // Calculate delay in milliseconds
        val now = System.currentTimeMillis()
        val scheduledTime = calendar.timeInMillis
        val delay = scheduledTime - now
        
        if (delay <= 0) {
            Log.w(TAG, "Cannot schedule notification in the past: ${preference.id}")
            return
        }
        
        val inputData = Data.Builder()
            .putString("title", preference.title)
            .putString("message", preference.message)
            .putString("preference_id", preference.id)
            .build()
        
        val workRequest = OneTimeWorkRequestBuilder<NotificationWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(preference.id)
            .build()
        
        workManager.enqueueUniqueWork(
            "${WORK_NAME_PREFIX}${preference.id}",
            ExistingWorkPolicy.REPLACE,
            workRequest
        )
        
        Log.d(TAG, "Scheduled notification: ${preference.id} for ${calendar.time}")
    }
    
    /**
     * Schedule daily recurring notification
     */
    fun scheduleRecurringNotification(preference: NotificationPreference) {
        if (!preference.enabled) {
            cancelNotification(preference.id)
            return
        }
        
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, preference.hour)
            set(Calendar.MINUTE, preference.minute)
            set(Calendar.SECOND, 0)
            
            // If time has passed today, schedule for tomorrow
            if (before(Calendar.getInstance())) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        
        val inputData = Data.Builder()
            .putString("title", preference.title)
            .putString("message", preference.message)
            .putString("preference_id", preference.id)
            .build()
        
        // Initial delay
        val now = System.currentTimeMillis()
        val scheduledTime = calendar.timeInMillis
        val initialDelay = scheduledTime - now
        
        val workRequest = PeriodicWorkRequestBuilder<NotificationWorker>(
            24, TimeUnit.HOURS,
            15, TimeUnit.MINUTES // Flex interval
        )
            .setInitialDelay(if (initialDelay > 0) initialDelay else 0, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .addTag(preference.id)
            .build()
        
        workManager.enqueueUniquePeriodicWork(
            "${WORK_NAME_PREFIX}${preference.id}",
            ExistingPeriodicWorkPolicy.REPLACE,
            workRequest
        )
        
        Log.d(TAG, "Scheduled recurring notification: ${preference.id} daily at ${calendar.get(Calendar.HOUR_OF_DAY)}:${calendar.get(Calendar.MINUTE)}")
    }
    
    /**
     * Fetch prayer times for today and tomorrow, schedule each as one-time work,
     * and arrange a daily refresh. Prayer times move each day, so a fixed
     * 24-hour periodic request is not suitable.
     */
    suspend fun schedulePrayerNotifications(
        prayerTimeService: PrayerTimeService,
        city: String,
        country: String,
        method: Int = 1,
        school: Int = 1,
        scheduleRefresh: Boolean = true
    ) {
        val dateFormat = java.text.SimpleDateFormat("dd-MM-yyyy", java.util.Locale.US)
        val today = java.util.Calendar.getInstance()
        val tomorrow = (today.clone() as java.util.Calendar).apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
        }
        val dates = listOf(today.time, tomorrow.time).map(dateFormat::format)
        var scheduledCount = 0
        val now = System.currentTimeMillis()

        dates.forEach { date ->
            val prayerTimes = prayerTimeService.getPrayerTimesForCity(
                city = city,
                country = country,
                method = method,
                school = school,
                date = date
            )
            prayerTimes.forEach prayerLoop@ { prayerTime ->
                val triggerAt = prayerTime.time.time
                if (triggerAt <= now) return@prayerLoop

                val message = when (prayerTime.name) {
                    PrayerTimeService.FAJR -> "My love, time for Fajr 🌅"
                    PrayerTimeService.DHUHR -> "Time for Dhuhr, my sunshine ☀️"
                    PrayerTimeService.ASR -> "Asr time, jaan 🤲"
                    PrayerTimeService.MAGHRIB -> "Maghrib prayer, my love 🌆"
                    PrayerTimeService.ISHA -> "Isha time, beautiful 🌙"
                    else -> "Time for ${prayerTime.name} prayer"
                }
                val inputData = Data.Builder()
                    .putString("title", "Prayer Time")
                    .putString("message", message)
                    .putString("preference_id", "prayer_${prayerTime.name.lowercase()}")
                    .build()
                val request = OneTimeWorkRequestBuilder<NotificationWorker>()
                    .setInitialDelay(triggerAt - now, TimeUnit.MILLISECONDS)
                    .setInputData(inputData)
                    .addTag("prayer_notifications")
                    .build()
                workManager.enqueueUniqueWork(
                    "prayer_${prayerTime.name.lowercase()}_${date.replace("-", "")}",
                    ExistingWorkPolicy.REPLACE,
                    request
                )
                scheduledCount++
            }
        }

        if (scheduledCount == 0) {
            throw IllegalStateException(
                "No upcoming prayer times could be scheduled for $city, $country. Check the location and try again."
            )
        }

        // Recalculate just after the next local midnight. This refreshes both
        // today's remaining prayers and tomorrow's schedule using fresh API data.
        val nextRefresh = java.util.Calendar.getInstance().apply {
            add(java.util.Calendar.DAY_OF_YEAR, 1)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 5)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        if (scheduleRefresh) {
            val refreshData = Data.Builder()
                .putString("city", city)
                .putString("country", country)
                .putInt("method", method)
                .putInt("school", school)
                .build()
            val refreshRequest = OneTimeWorkRequestBuilder<PrayerScheduleRefreshWorker>()
                .setInitialDelay(
                    (nextRefresh.timeInMillis - System.currentTimeMillis()).coerceAtLeast(0),
                    TimeUnit.MILLISECONDS
                )
                .setInputData(refreshData)
                .addTag("prayer_schedule_refresh")
                .build()
            workManager.enqueueUniqueWork(
                "prayer_schedule_refresh",
                ExistingWorkPolicy.REPLACE,
                refreshRequest
            )
        }
        Log.d(TAG, "Scheduled $scheduledCount upcoming prayer notifications for $city, $country")
    }

    /**
     * Cancel a scheduled notification
     */
    fun cancelNotification(id: String) {
        workManager.cancelUniqueWork("${WORK_NAME_PREFIX}$id")
        Log.d(TAG, "Cancelled notification: $id")
    }
    
    /**
     * Cancel all notifications
     */
    fun cancelAllNotifications() {
        workManager.cancelAllWork()
        Log.d(TAG, "Cancelled all notifications")
    }
}

