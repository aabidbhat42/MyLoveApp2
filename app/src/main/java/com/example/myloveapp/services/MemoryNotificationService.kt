package com.example.myloveapp.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.myloveapp.data.models.PhotoMemory
import java.util.Calendar
import kotlin.random.Random

/**
 * Service for scheduling random memory reminder notifications
 * 
 * Shows pop-up notifications like:
 * - "Remember this day? I still do 💕"
 * - Displays a random photo from memories
 */
class MemoryNotificationService(private val context: Context) {
    
    companion object {
        private const val TAG = "MemoryNotificationService"
        const val ACTION_MEMORY_REMINDER = "com.example.myloveapp.MEMORY_REMINDER"
    }
    
    private val alarmManager: AlarmManager? = 
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
    
    private val random = Random.Default
    
    /**
     * Schedule random memory reminders
     * Shows notifications at random times throughout the day
     */
    fun scheduleRandomMemoryReminders() {
        try {
            // Schedule 2-3 random reminders per day
            val reminderTimes = generateRandomTimes(count = random.nextInt(2, 4))
            
            reminderTimes.forEachIndexed { index, time ->
                scheduleMemoryReminderAtTime(time.first, time.second, index)
            }
            
            Log.d(TAG, "Scheduled ${reminderTimes.size} memory reminders")
        } catch (e: Exception) {
            Log.e(TAG, "Error scheduling memory reminders: ${e.message}", e)
        }
    }
    
    /**
     * Schedule a single memory reminder at specific time
     */
    private fun scheduleMemoryReminderAtTime(hour: Int, minute: Int, requestCode: Int) {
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
            
            val intent = Intent(context, MemoryReceiver::class.java).apply {
                action = ACTION_MEMORY_REMINDER
            }
            
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                2000 + requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            
            // Check if we can schedule exact alarms (Android 12+)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (alarmManager?.canScheduleExactAlarms() != true) {
                    Log.w(TAG, "Cannot schedule exact alarms - using inexact")
                    alarmManager?.set(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                    return
                }
            }
            
            alarmManager?.set(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
            
            Log.d(TAG, "Memory reminder scheduled for ${calendar.time}")
        } catch (e: Exception) {
            Log.e(TAG, "Error scheduling memory reminder: ${e.message}", e)
        }
    }
    
    /**
     * Generate random times throughout the day
     */
    private fun generateRandomTimes(count: Int): List<Pair<Int, Int>> {
        val times = mutableListOf<Pair<Int, Int>>()
        
        repeat(count) {
            // Random time between 9 AM and 9 PM
            val hour = random.nextInt(9, 21)
            val minute = random.nextInt(0, 60)
            times.add(Pair(hour, minute))
        }
        
        return times.sortedBy { it.first * 60 + it.second }
    }
    
    /**
     * Cancel all memory reminders
     */
    fun cancelAllReminders() {
        try {
            // Cancel all possible reminder requests (0-9)
            for (i in 0..9) {
                val intent = Intent(context, MemoryReceiver::class.java).apply {
                    action = ACTION_MEMORY_REMINDER
                }
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    2000 + i,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                alarmManager?.cancel(pendingIntent)
            }
            Log.d(TAG, "All memory reminders cancelled")
        } catch (e: Exception) {
            Log.e(TAG, "Error cancelling memory reminders: ${e.message}", e)
        }
    }
}

/**
 * BroadcastReceiver for memory reminder notifications
 */
class MemoryReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            MemoryNotificationService.ACTION_MEMORY_REMINDER -> {
                // Get random photo and show notification
                // This will be called from the ViewModel or Service that has access to repository
                val messages = listOf(
                    "Remember this day? I still do 💕",
                    "Thinking of you, beautiful 💫",
                    "Look at this memory, my love 🌸",
                    "This moment still makes me smile ✨",
                    "Remember when? I treasure this 💜",
                    "A beautiful memory, my world 🌺",
                    "This day was special, wasn't it? 💕",
                    "Look at us, my love 💫"
                )
                val message = messages.random(kotlin.random.Random.Default)
                
                NotificationService.showNotification(
                    context,
                    channelId = "memory_reminders",
                    title = "Memory Reminder",
                    message = message,
                    notificationId = 3000 + Random.Default.nextInt(1000)
                )
            }
        }
    }
}

