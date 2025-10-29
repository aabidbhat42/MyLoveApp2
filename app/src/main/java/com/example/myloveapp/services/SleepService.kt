package com.example.myloveapp.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.myloveapp.data.models.SleepEntry
import com.example.myloveapp.data.models.SleepHabit
import java.util.Calendar

/**
 * Service for managing sleep/wake reminders and alarms
 * 
 * Features:
 * - Sleep reminder notifications
 * - Wake alarm with custom messages
 * - Adaptive scheduling based on learned habits
 */
class SleepService(private val context: Context) {
    
    companion object {
        private const val TAG = "SleepService"
        const val ACTION_SLEEP_REMINDER = "com.example.myloveapp.SLEEP_REMINDER"
        const val ACTION_WAKE_ALARM = "com.example.myloveapp.WAKE_ALARM"
    }
    
    private val alarmManager: AlarmManager? = 
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    
    /**
     * Schedule sleep reminder notification
     * 
     * @param hour Hour of day (0-23)
     * @param minute Minute (0-59)
     * @param message Custom reminder message
     */
    fun scheduleSleepReminder(hour: Int, minute: Int, message: String) {
        try {
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                
                // If time has passed today, schedule for tomorrow
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            
            val intent = Intent(context, SleepReceiver::class.java).apply {
                action = ACTION_SLEEP_REMINDER
                putExtra("message", message)
            }
            
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            // Check if we can schedule exact alarms (Android 12+)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (alarmManager?.canScheduleExactAlarms() != true) {
                    Log.w(TAG, "Cannot schedule exact alarms - permission may be required")
                    // Fallback to inexact alarm
                    alarmManager?.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                    return
                }
            }
            
            alarmManager?.setRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
            
            Log.d(TAG, "Sleep reminder scheduled for ${calendar.time}")
        } catch (e: Exception) {
            Log.e(TAG, "Error scheduling sleep reminder: ${e.message}", e)
        }
    }
    
    /**
     * Schedule wake alarm with custom message
     * 
     * @param hour Hour of day (0-23)
     * @param minute Minute (0-59)
     * @param message Custom wake message
     */
    fun scheduleWakeAlarm(hour: Int, minute: Int, message: String) {
        try {
            val calendar = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                
                // If time has passed today, schedule for tomorrow
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            
            val intent = Intent(context, SleepReceiver::class.java).apply {
                action = ACTION_WAKE_ALARM
                putExtra("message", message)
            }
            
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1002,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            // Check if we can schedule exact alarms (Android 12+)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (alarmManager?.canScheduleExactAlarms() != true) {
                    Log.w(TAG, "Cannot schedule exact alarms - permission may be required")
                    // Fallback to inexact alarm
                    alarmManager?.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                    return
                }
            }
            
            alarmManager?.setRepeating(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                AlarmManager.INTERVAL_DAY,
                pendingIntent
            )
            
            Log.d(TAG, "Wake alarm scheduled for ${calendar.time}")
        } catch (e: Exception) {
            Log.e(TAG, "Error scheduling wake alarm: ${e.message}", e)
        }
    }
    
    /**
     * Cancel sleep reminder
     */
    fun cancelSleepReminder() {
        try {
            val intent = Intent(context, SleepReceiver::class.java).apply {
                action = ACTION_SLEEP_REMINDER
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager?.cancel(pendingIntent)
            Log.d(TAG, "Sleep reminder cancelled")
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling sleep reminder: ${e.message}", e)
        }
    }
    
    /**
     * Cancel wake alarm
     */
    fun cancelWakeAlarm() {
        try {
            val intent = Intent(context, SleepReceiver::class.java).apply {
                action = ACTION_WAKE_ALARM
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                1002,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager?.cancel(pendingIntent)
            Log.d(TAG, "Wake alarm cancelled")
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling wake alarm: ${e.message}", e)
        }
    }
}

/**
 * BroadcastReceiver for sleep reminders and wake alarms
 * Note: This needs to be registered in AndroidManifest.xml
 */
class SleepReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            SleepService.ACTION_SLEEP_REMINDER -> {
                val message = intent.getStringExtra("message") 
                    ?: "Close your eyes, my world. Tomorrow waits for you softly 🌙."
                
                // Show notification
                NotificationService.showNotification(
                    context,
                    channelId = "sleep_reminders",
                    title = "Sleep Reminder",
                    message = message,
                    notificationId = 2001
                )
            }
            SleepService.ACTION_WAKE_ALARM -> {
                val message = intent.getStringExtra("message") 
                    ?: "Good morning, my love 🌅 Time to wake up gently ✨"
                
                // Show notification
                NotificationService.showNotification(
                    context,
                    channelId = "wake_alarms",
                    title = "Wake Up",
                    message = message,
                    notificationId = 2002
                )
            }
        }
    }
}

