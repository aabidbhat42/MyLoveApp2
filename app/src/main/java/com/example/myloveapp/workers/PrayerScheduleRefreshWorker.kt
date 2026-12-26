package com.example.myloveapp.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.myloveapp.services.NotificationScheduler
import com.example.myloveapp.services.PrayerTimeService
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Refreshes the next two days of prayer notifications using the saved city.
 * A successor refresh is appended after this worker completes successfully.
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
                school = school,
                scheduleRefresh = false
            )

            val nextRefresh = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 5)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val nextData = Data.Builder()
                .putString("city", city)
                .putString("country", country)
                .putInt("method", method)
                .putInt("school", school)
                .build()
            val nextRequest = OneTimeWorkRequestBuilder<PrayerScheduleRefreshWorker>()
                .setInitialDelay(
                    (nextRefresh.timeInMillis - System.currentTimeMillis()).coerceAtLeast(0),
                    TimeUnit.MILLISECONDS
                )
                .setInputData(nextData)
                .addTag("prayer_schedule_refresh")
                .build()
            WorkManager.getInstance(applicationContext).enqueueUniqueWork(
                "prayer_schedule_refresh",
                ExistingWorkPolicy.APPEND_OR_REPLACE,
                nextRequest
            )
            Result.success()
        } catch (_: Exception) {
            // WorkManager applies its backoff policy and retries temporary API failures.
            Result.retry()
        }
    }
}
