package com.example.myloveapp.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.myloveapp.MainActivity
import com.example.myloveapp.R
import com.example.myloveapp.models.NotificationPreference
import java.util.*

/**
 * Service for managing personalized notifications
 */
class NotificationService(private val context: Context) {
    
    companion object {
        private const val CHANNEL_ID = "mylove_notifications"
        private const val CHANNEL_NAME = "My Love Notifications"
        private const val CHANNEL_DESCRIPTION = "Personalized reminders and prayer times"
        private const val TAG = "NotificationService"
        
        // Notification IDs
        private var notificationIdCounter = 1000
        
        fun getNextNotificationId(): Int {
            return notificationIdCounter++
        }
        
        /**
         * Static method to show notification (for use in BroadcastReceiver)
         */
        fun showNotification(
            context: Context,
            channelId: String,
            title: String,
            message: String,
            notificationId: Int
        ) {
            try {
                val notificationManager = NotificationManagerCompat.from(context)
                
                // Check permission before showing notification
                if (!notificationManager.areNotificationsEnabled()) {
                    android.util.Log.w(TAG, "Notifications are disabled by user")
                    return
                }
                
                // Create channel if needed
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val channel = NotificationChannel(
                        channelId,
                        "Sleep Reminders",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Sleep and wake reminders"
                    }
                    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    manager.createNotificationChannel(channel)
                }
                
                val intent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                
                val pendingIntent = PendingIntent.getActivity(
                    context,
                    0,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE
                )
                
                val builder = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setDefaults(NotificationCompat.DEFAULT_ALL)
                
                // Check permission explicitly
                try {
                    notificationManager.notify(notificationId, builder.build())
                } catch (e: SecurityException) {
                    android.util.Log.e(TAG, "Permission denied for notifications: ${e.message}", e)
                }
            } catch (e: Exception) {
                android.util.Log.e(TAG, "Error showing notification: ${e.message}", e)
            }
        }
    }
    
    private val notificationManager = NotificationManagerCompat.from(context)
    
    init {
        createNotificationChannel()
    }
    
    /**
     * Create notification channel for Android O and above
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESCRIPTION
                enableVibration(true)
                enableLights(true)
            }
            
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }
    
    /**
     * Show a personalized notification
     */
    fun showNotification(
        title: String,
        message: String,
        preference: NotificationPreference? = null
    ) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE
            )
            
            val notificationId = getNextNotificationId()
            
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_email)
                .setContentTitle(title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
            
            // Apply custom preferences
            preference?.let {
                if (!it.soundEnabled) {
                    builder.setSilent(true)
                }
                if (!it.vibrationEnabled) {
                    builder.setVibrate(null)
                }
                it.customSound?.let { soundUri ->
                    // Can add custom sound URI here if needed
                }
            }
            
            if (notificationManager.areNotificationsEnabled()) {
                notificationManager.notify(notificationId, builder.build())
                Log.d(TAG, "Notification shown: $title")
            } else {
                Log.w(TAG, "Notifications are disabled by user")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error showing notification: ${e.message}", e)
        }
    }

    /**
     * Cycle reminders use their own channel and a generic lock-screen version.
     * Prayer and other reminders keep [showNotification].
     */
    fun showCycleCareNotification(title: String, message: String, notificationId: Int) {
        try {
            if (!notificationManager.areNotificationsEnabled()) {
                Log.w(TAG, "Cycle reminder skipped because notifications are disabled")
                return
            }
            ensureCycleReminderChannel()
            Log.i(TAG, "Posting cycle reminder $notificationId")
            notificationManager.notify(notificationId, buildCycleCareNotification(title, message))
            Log.i(TAG, "Posted cycle reminder $notificationId")
        } catch (e: SecurityException) {
            Log.w(TAG, "Cycle reminder permission denied: ${e.message}")
        } catch (e: RuntimeException) {
            Log.e(TAG, "Error showing cycle reminder: ${e.message}", e)
            throw e
        }
    }

    fun buildCycleCareNotification(title: String, message: String): Notification {
        ensureCycleReminderChannel()
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_OPEN_CYCLE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            CYCLE_REMINDER_CONTENT_REQUEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val publicText = cycleReminderLockScreenText()
        // Density-bucket status icon. A nodpi bitmap is treated as its pixel size in dp
        // and SystemUI can kill the process while creating the status-bar icon.
        // No BigTextStyle: its RemoteViews are inflated in the system process and a
        // failure there is delivered later as a process-killing RemoteServiceException.
        val icon = R.drawable.ic_stat_reminder
        val publicVersion = baseCycleNotification()
            .setSmallIcon(icon)
            .setContentTitle(publicText.first)
            .setContentText(publicText.second)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .build()
        val built = baseCycleNotification()
            .setSmallIcon(icon)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(Notification.PRIORITY_DEFAULT)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            built.setOnlyAlertOnce(true)
        }
        return built.build().apply {
            flags = flags or Notification.FLAG_ONLY_ALERT_ONCE or Notification.FLAG_AUTO_CANCEL
        }
    }

    private fun baseCycleNotification(): Notification.Builder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(context, CYCLE_REMINDER_CHANNEL_ID)
        } else {
            Notification.Builder(context)
        }
    }

    private fun ensureCycleReminderChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CYCLE_REMINDER_CHANNEL_ID,
            "Cycle reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Private cycle log and estimate reminders"
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }
    
    /**
     * Show prayer time notification
     */
    fun showPrayerNotification(prayerName: String, prayerTime: String) {
        val personalizedMessages = mapOf(
            "Fajr" to "My love, time for Fajr 🌅",
            "Dhuhr" to "Time for Dhuhr, my sunshine ☀️",
            "Asr" to "Asr time, jaan 🤲",
            "Maghrib" to "Maghrib prayer, my love 🌆",
            "Isha" to "Isha time, beautiful 🌙"
        )
        
        val message = personalizedMessages[prayerName] ?: "Time for $prayerName prayer"
        showNotification("Prayer Time", message)
    }
    
    /**
     * Show rest reminder
     */
    fun showRestReminder() {
        showNotification(
            "Rest Reminder",
            "It's time to rest, my sunshine 🌙"
        )
    }
    
    /**
     * Show water reminder
     */
    fun showWaterReminder() {
        showNotification(
            "Hydration Reminder",
            "Don't forget your water, jaan 💧"
        )
    }
    
    /**
     * Cancel all notifications
     */
    fun cancelAllNotifications() {
        notificationManager.cancelAll()
    }
}

