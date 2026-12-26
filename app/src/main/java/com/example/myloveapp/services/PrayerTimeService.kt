package com.example.myloveapp.services

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

/**
 * Service to fetch prayer times from AlAdhan API
 * API: https://aladhan.com/prayer-times-api
 */
class PrayerTimeService {
    
    companion object {
        private const val BASE_URL = "https://api.aladhan.com/v1/timings"
        private const val TAG = "PrayerTimeService"
        
        // Prayer names
        const val FAJR = "Fajr"
        const val SUNRISE = "Sunrise"
        const val DHUHR = "Dhuhr"
        const val ASR = "Asr"
        const val MAGHRIB = "Maghrib"
        const val ISHA = "Isha"
    }
    
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val gson = Gson()
    
    data class PrayerTimesResponse(
        val code: Int,
        val status: String,
        val data: PrayerTimesData?
    )
    
    data class PrayerTimesData(
        val timings: PrayerTimings?
    )
    
    data class PrayerTimings(
        val Fajr: String?,
        val Sunrise: String?,
        val Dhuhr: String?,
        val Asr: String?,
        val Maghrib: String?,
        val Isha: String?
    )
    
    data class PrayerTime(
        val name: String,
        val time: Date,
        val timeString: String
    )
    
    /**
     * Fetch prayer times for a given location
     * @param latitude Latitude of the user's selected location.
     * @param longitude Longitude of the user's selected location.
     * @param date Date in format DD-MM-YYYY (optional, defaults to today)
     * @return List of PrayerTime objects
     */
    suspend fun getPrayerTimes(
        latitude: Double = 0.0,
        longitude: Double = 0.0,
        date: String? = null
    ): List<PrayerTime> = withContext(Dispatchers.IO) {
        try {
            val today = date ?: SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
            
            // Never silently substitute another city: prayer times depend on location.
            if (!latitude.isFinite() || !longitude.isFinite() ||
                latitude !in -90.0..90.0 || longitude !in -180.0..180.0 ||
                (latitude == 0.0 && longitude == 0.0)
            ) {
                Log.w(TAG, "Valid coordinates are required to calculate prayer times")
                return@withContext emptyList()
            }
            val url = "$BASE_URL/$today?latitude=$latitude&longitude=$longitude&method=2"
            
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
            
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()
            
            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "Failed to fetch prayer times: HTTP ${response.code}")
                return@withContext emptyList()
            }
            
            val prayerResponse = gson.fromJson(responseBody, PrayerTimesResponse::class.java)
            val timings = prayerResponse.data?.timings ?: return@withContext emptyList()
            
            val prayerTimes = mutableListOf<PrayerTime>()
            val dateFormat = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US)
            
            // Parse each prayer time
            timings.Fajr?.let { timeStr ->
                try {
                    val time = dateFormat.parse("$today $timeStr")
                    time?.let {
                        prayerTimes.add(PrayerTime(FAJR, it, timeStr))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing Fajr time: ${e.message}")
                }
            }
            
            timings.Dhuhr?.let { timeStr ->
                try {
                    val time = dateFormat.parse("$today $timeStr")
                    time?.let {
                        prayerTimes.add(PrayerTime(DHUHR, it, timeStr))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing Dhuhr time: ${e.message}")
                }
            }
            
            timings.Asr?.let { timeStr ->
                try {
                    val time = dateFormat.parse("$today $timeStr")
                    time?.let {
                        prayerTimes.add(PrayerTime(ASR, it, timeStr))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing Asr time: ${e.message}")
                }
            }
            
            timings.Maghrib?.let { timeStr ->
                try {
                    val time = dateFormat.parse("$today $timeStr")
                    time?.let {
                        prayerTimes.add(PrayerTime(MAGHRIB, it, timeStr))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing Maghrib time: ${e.message}")
                }
            }
            
            timings.Isha?.let { timeStr ->
                try {
                    val time = dateFormat.parse("$today $timeStr")
                    time?.let {
                        prayerTimes.add(PrayerTime(ISHA, it, timeStr))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error parsing Isha time: ${e.message}")
                }
            }
            
            prayerTimes.sortBy { it.time }
            return@withContext prayerTimes
            
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching prayer times: ${e.message}", e)
            return@withContext emptyList()
        }
    }
    
    /**
     * Fetch prayer times for a manually selected city. AlAdhan's city endpoint
     * avoids silently substituting device coordinates or another location.
     */
    suspend fun getPrayerTimesForCity(
        city: String,
        country: String,
        method: Int = 1,
        school: Int = 1,
        date: String? = null
    ): List<PrayerTime> = withContext(Dispatchers.IO) {
        val cleanCity = city.trim()
        val cleanCountry = country.trim()
        if (cleanCity.isBlank() || cleanCountry.isBlank() || method !in 0.. calculationMethodMax ||
            school !in 0..1
        ) return@withContext emptyList()

        try {
            val today = date ?: SimpleDateFormat("dd-MM-yyyy", Locale.US).format(Date())
            val url = "https://api.aladhan.com/v1/timingsByCity/$today".toHttpUrl().newBuilder()
                .addQueryParameter("city", cleanCity)
                .addQueryParameter("country", cleanCountry)
                .addQueryParameter("method", method.toString())
                .addQueryParameter("school", school.toString())
                .build()
            val request = Request.Builder().url(url).get().build()
            val response = okHttpClient.newCall(request).execute()
            val body = response.body?.string()
            if (!response.isSuccessful || body == null) {
                Log.e(TAG, "City prayer-time request failed: HTTP ${response.code}")
                return@withContext emptyList()
            }
            val parsedResponse = gson.fromJson(body, PrayerTimesResponse::class.java)
            val timings = parsedResponse.data?.timings ?: return@withContext emptyList()
            val rawMeta = (gson.fromJson(body, Map::class.java) as? Map<*, *>)?.get("data") as? Map<*, *>
            val meta = rawMeta?.get("meta") as? Map<*, *>
            val timezoneName = meta?.get("timezone") as? String
            val dateFormat = SimpleDateFormat("dd-MM-yyyy HH:mm", Locale.US).apply {
                if (!timezoneName.isNullOrBlank()) timeZone = TimeZone.getTimeZone(timezoneName)
            }
            val entries = listOf(
                FAJR to timings.Fajr,
                DHUHR to timings.Dhuhr,
                ASR to timings.Asr,
                MAGHRIB to timings.Maghrib,
                ISHA to timings.Isha
            )
            entries.mapNotNull { (name, raw) ->
                val clock = raw?.substringBefore(" ")?.trim() ?: return@mapNotNull null
                try {
                    val parsed = dateFormat.parse("$today $clock") ?: return@mapNotNull null
                    PrayerTime(name, parsed, clock)
                } catch (e: Exception) {
                    Log.w(TAG, "Could not parse $name time '$raw'", e)
                    null
                }
            }.sortedBy { it.time }
        } catch (e: Exception) {
            Log.e(TAG, "Could not fetch prayer times for $cleanCity, $cleanCountry", e)
            emptyList()
        }
    }

    private val calculationMethodMax = 23

    /**
     * Get next prayer time from current time
     */
    suspend fun getNextPrayerTime(
        latitude: Double = 0.0,
        longitude: Double = 0.0
    ): PrayerTime? {
        val allPrayerTimes = getPrayerTimes(latitude, longitude)
        val now = Date()
        
        return allPrayerTimes.firstOrNull { it.time.after(now) }
    }
}

