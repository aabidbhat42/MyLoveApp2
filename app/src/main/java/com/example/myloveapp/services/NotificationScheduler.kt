package com.example.myloveapp.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.work.*
import com.example.myloveapp.models.NotificationPreference
import com.example.myloveapp.workers.NotificationWorker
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
     * Schedule prayer time notifications using AlAdhan API
     */
    suspend fun schedulePrayerNotifications(
        prayerTimeService: PrayerTimeService,
        city: String,
        country: String,
        method: Int = 1,
        school: Int = 1
    ) {
        val prayerTimes = prayerTimeService.getPrayerTimesForCity(city, country, method, school)
        if (prayerTimes.isEmpty()) {
            throw IllegalStateException("No prayer times returned for $city, $country. Check the location spelling and try again.")
        }
        
        prayerTimes.forEach { prayerTime ->
            val preference = NotificationPreference(
                id = "prayer_${prayerTime.name.lowercase()}",
                enabled = true,
                title = "Prayer Time",
                message = when (prayerTime.name) {
                    PrayerTimeService.FAJR -> "My love, time for Fajr 🌅"
                    PrayerTimeService.DHUHR -> "Time for Dhuhr, my sunshine ☀️"
                    PrayerTimeService.ASR -> "Asr time, jaan 🤲"
                    PrayerTimeService.MAGHRIB -> "Maghrib prayer, my love 🌆"
                    PrayerTimeService.ISHA -> "Isha time, beautiful 🌙"
                    else -> "Time for ${prayerTime.name} prayer"
                },
                hour = {
                    val cal = Calendar.getInstance()
                    cal.time = prayerTime.time
                    cal.get(Calendar.HOUR_OF_DAY)
                }(),
                minute = {
                    val cal = Calendar.getInstance()
                    cal.time = prayerTime.time
                    cal.get(Calendar.MINUTE)
                }(),
                soundEnabled = true,
                vibrationEnabled = true
            )
            
            scheduleRecurringNotification(preference)
        }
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

