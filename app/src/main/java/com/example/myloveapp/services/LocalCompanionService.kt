package com.example.myloveapp.services

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Hybrid companion: answers locally when possible, falls back to internet when needed.
 */
class LocalCompanionService(private val context: Context? = null) {

    private val affectionateOpeners = listOf(
        "My love", "Jaan", "Sunshine", "Habibi", "My heart"
    )

    private val localKnowledge = mapOf(
        listOf("prayer", "salah", "fajr", "dhuhr", "asr", "maghrib", "isha") to
            "Prayer times are shown in the Islam tab. They update based on your location when available.",
        listOf("quran", "surah", "ayah", "verse") to
            "You can read the Quran in the Islam section. It includes Arabic and translations.",
        listOf("cycle", "period", "menstrual", "pms", "cramp") to
            "Your cycle tracker is in the Mood tab. Log how you feel and it will learn your patterns.",
        listOf("sleep", "tired", "rest") to
            "Sleep tracking is available from the chat shortcuts. Be kind to your rest.",
        listOf("photo", "memory", "picture") to
            "Your private photo memories live in the Photos tab.",
        listOf("sad", "anxious", "stress", "down", "hurt", "cry") to
            "I'm here. Whatever you're feeling is valid. You don't have to carry it alone.",
        listOf("love", "miss you", "heart") to
            "I love you too. Always."
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    suspend fun generateResponse(userMessage: String): String = withContext(Dispatchers.IO) {
        val lower = userMessage.lowercase().trim()
        val opener = affectionateOpeners.random()

        // 1. Try local knowledge first
        for ((keywords, answer) in localKnowledge) {
            if (keywords.any { lower.contains(it) }) {
                return@withContext "$opener, $answer"
            }
        }

        // 2. Simple local replies for common chat
        if (lower.length < 60 && !lower.contains("?")) {
            return@withContext "$opener, I'm listening. Tell me more."
        }

        // 3. Internet fallback if network is available
        if (isOnline()) {
            val internetAnswer = tryInternetSearch(userMessage)
            if (internetAnswer != null) {
                return@withContext "$opener, I looked that up: $internetAnswer"
            }
        }

        // 4. Final offline fallback
        "$opener, I don't have that information offline right now."
    }

    private fun isOnline(): Boolean {
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun tryInternetSearch(query: String): String? {
        return try {
            // Lightweight free endpoint (DuckDuckGo instant answer style)
            val url = "https://api.duckduckgo.com/?q=${java.net.URLEncoder.encode(query, "UTF-8")}&format=json&no_html=1&skip_disambig=1"
            val request = Request.Builder().url(url).build()
            val response = client.newCall(request).execute()
            val body = response.body?.string() ?: return null

            // Very simple extraction of AbstractText if present
            val abstractRegex = "\"AbstractText\":?\s*:\s*\"(.*?)\"".toRegex()
            val match = abstractRegex.find(body)
            match?.groupValues?.get(1)?.takeIf { it.isNotBlank() }?.take(280)
        } catch (e: Exception) {
            null
        }
    }
}
