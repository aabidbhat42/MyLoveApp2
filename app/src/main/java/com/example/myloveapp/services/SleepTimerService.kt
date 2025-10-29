package com.example.myloveapp.services

import android.content.Context
import com.example.myloveapp.services.QuranService
import kotlin.random.Random

/**
 * Service for sleep timer with Quranic quotes and motivational messages
 * 
 * Shows rotating inspirational content during sleep timer
 */
class SleepTimerService(private val context: Context) {
    
    companion object {
        private const val TAG = "SleepTimerService"
    }
    
    private val random = Random.Default
    
    /**
     * Get a random soothing message for sleep
     * Mixes Quranic quotes and motivational messages
     */
    suspend fun getSleepQuote(): String {
        // Try to get a Quranic verse, fallback to motivational message
        return try {
            val quranService = QuranService()
            val verse = quranService.getRandomVerse()
            if (verse != null && verse.arabicText.isNotEmpty()) {
                val translation = if (verse.englishTranslation.isNotEmpty()) {
                    verse.englishTranslation
                } else {
                    "Translation unavailable"
                }
                "${verse.arabicText}\n\n$translation\n— ${verse.surahNameEnglish}, Ayah ${verse.ayahNumber}"
            } else {
                getMotivationalSleepMessage()
            }
        } catch (e: Exception) {
            android.util.Log.e(TAG, "Error fetching Quranic verse: ${e.message}")
            getMotivationalSleepMessage()
        }
    }
    
    /**
     * Get a motivational sleep message
     */
    private fun getMotivationalSleepMessage(): String {
        val messages = listOf(
            "Close your eyes, my world. Tomorrow waits for you softly 🌙",
            "Rest now, beautiful. Your dreams are weaving themselves gently 💫",
            "Let go of today, my love. Peace awaits in your sleep 🌸",
            "Sleep well, beautiful soul. Tomorrow brings new beginnings ✨",
            "Rest deeply, my love. You've done well today 💕",
            "Close your eyes and breathe. All is well, all is peaceful 🌊",
            "Sleep gently, beautiful. The world will wait for you 🌙",
            "Rest now, my love. Tomorrow you'll shine brighter ✨",
            "Let peace fill you, beautiful. Sleep comes to heal 💜",
            "Rest your heart, my love. Everything will be okay 🌸"
        )
        return messages.random(random)
    }
    
    /**
     * Get morning motivation message
     */
    fun getMorningMessage(): String {
        val messages = listOf(
            "Good morning, my love 🌅 Today is a gift — embrace it gently ✨",
            "Rise softly, beautiful 🌸 A new day waits with possibilities 💫",
            "Morning, my love 🌺 You have the strength for whatever comes 💪",
            "Good morning, beautiful ☀️ Today you'll shine, just as you are ✨",
            "Rise and greet the day, my love 🌅 Everything is going to be okay 💕",
            "Morning, beautiful soul 🌙 Take it one moment at a time today 🌊",
            "Good morning, my love 🌟 You're more capable than you know 💫",
            "Rise gently, beautiful 🌸 Today is fresh — no mistakes yet ✨",
            "Morning, my love 💜 You deserve peace and happiness today 🌸",
            "Good morning, beautiful 🌅 You're doing great — keep going 💪"
        )
        return messages.random(random)
    }
    
    /**
     * Get sleep reminder message variations
     */
    fun getSleepReminderMessage(): String {
        val messages = listOf(
            "Close your eyes, my world. Tomorrow waits for you softly 🌙",
            "It's time to rest, my sunshine 🌙 Your body needs care tonight 💕",
            "Gentle reminder: Let yourself unwind, my love 🌸 Sleep comes when you're ready ✨",
            "Time to slow down, beautiful 💫 Let the day end with peace 🌊",
            "Rest is calling, my love 🌙 Close your eyes and breathe deeply 💜",
            "It's your time to rest, beautiful ✨ Tomorrow will wait for you 🌸",
            "Slow down now, my love 🌙 Let sleep take you gently 💕",
            "Time for rest, beautiful soul 🌺 Your body is asking for peace ✨",
            "Let go of the day, my love 🌊 Sleep comes to restore you 🌙",
            "Close your eyes slowly, beautiful 💫 Rest is waiting for you 🌸"
        )
        return messages.random(random)
    }
}

