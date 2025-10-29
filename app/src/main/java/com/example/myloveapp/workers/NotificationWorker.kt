package com.example.myloveapp.workers

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.ListenableWorker
import com.example.myloveapp.services.NotificationService

/**
 * Worker to show scheduled notifications
 */
class NotificationWorker(
    context: Context,
    params: WorkerParameters
) : Worker(context, params) {
    
    override fun doWork(): Result {
        return try {
            val title = inputData.getString("title") ?: "My Love"
            val message = inputData.getString("message") ?: "Reminder"
            
            val notificationService = NotificationService(applicationContext)
            notificationService.showNotification(title, message)
            
            Result.success()
        } catch (e: Exception) {
            Result.failure()
        }
    }
}

