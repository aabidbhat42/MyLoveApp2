package com.example.myloveapp.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.myloveapp.services.NotificationScheduler
import com.example.myloveapp.services.PrayerTimeService

/**
 * Refreshes the next two days of prayer notifications using the saved city.
 * The scheduler enqueues the next daily refresh after successfully fetching times.
 */
class PrayerScheduleRefreshWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val city = inputData.getString("city")?.trim().orEmpty()
        val country = inputData.getString("country")?.trim().orEmpty()
        val method = inputData.getInt("method", 1)
        val school = inputData.getInt("school", 1)

        if (city.isBlank() || country.isBlank()) return Result.failure()

        return try {
            NotificationScheduler(applicationContext).schedulePrayerNotifications(
                prayerTimeService = PrayerTimeService(),
                city = city,
                country = country,
                method = method,
                school = school
            )
            Result.success()
        } catch (_: Exception) {
            // WorkManager applies its backoff policy and retries temporary API failures.
            Result.retry()
        }
    }
}
