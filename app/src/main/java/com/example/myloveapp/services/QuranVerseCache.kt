package com.example.myloveapp.services

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import java.text.SimpleDateFormat
import java.util.*

/**
 * Cache manager for daily Quran verses
 * Stores verse locally using SharedPreferences so the same verse shows throughout the day
 */
class QuranVerseCache(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "QuranVerseCache"
        private const val KEY_CACHED_VERSE = "cached_verse"
        private const val KEY_CACHE_DATE = "cache_date"
        private const val DATE_FORMAT = "yyyy-MM-dd"
    }
    
    private val sharedPrefs: SharedPreferences = 
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()
    private val dateFormat = SimpleDateFormat(DATE_FORMAT, Locale.US)
    
    /**
     * Get today's date as a string
     */
    private fun getTodayDateString(): String {
        return dateFormat.format(Date())
    }
    
    /**
     * Check if cached verse exists and is from today
     */
    fun hasValidCache(): Boolean {
        val cachedDate = sharedPrefs.getString(KEY_CACHE_DATE, null)
        return cachedDate == getTodayDateString() && getCachedVerse() != null
    }
    
    /**
     * Get cached verse if it exists and is from today
     */
    fun getCachedVerse(): QuranService.QuranVerse? {
        try {
            val cachedDate = sharedPrefs.getString(KEY_CACHE_DATE, null)
            val today = getTodayDateString()
            
            // Only return cached verse if it's from today
            if (cachedDate != today) {
                return null
            }
            
            val verseJson = sharedPrefs.getString(KEY_CACHED_VERSE, null)
            if (verseJson == null) {
                return null
            }
            
            // Parse the cached verse
            val verseData = gson.fromJson(verseJson, Map::class.java) as? Map<*, *>
                ?: return null
            
            val cachedAudioUrl = verseData["audioUrl"] as? String
            return QuranService.QuranVerse(
                surahNumber = (verseData["surahNumber"] as? Double)?.toInt() ?: 0,
                surahName = verseData["surahName"] as? String ?: "",
                surahNameEnglish = verseData["surahNameEnglish"] as? String ?: "",
                ayahNumber = (verseData["ayahNumber"] as? Double)?.toInt() ?: 0,
                arabicText = verseData["arabicText"] as? String ?: "",
                englishTranslation = verseData["englishTranslation"] as? String ?: "",
                transliteration = verseData["transliteration"] as? String ?: "",
                audioUrl = cachedAudioUrl?.takeIf { it.isNotEmpty() }
            )
        } catch (e: Exception) {
            android.util.Log.e("QuranVerseCache", "Error reading cached verse: ${e.message}")
            return null
        }
    }
    
    /**
     * Cache a verse for today
     */
    fun cacheVerse(verse: QuranService.QuranVerse) {
        try {
            val verseData = mapOf(
                "surahNumber" to verse.surahNumber,
                "surahName" to verse.surahName,
                "surahNameEnglish" to verse.surahNameEnglish,
                "ayahNumber" to verse.ayahNumber,
                "arabicText" to verse.arabicText,
                "englishTranslation" to verse.englishTranslation,
                "transliteration" to verse.transliteration,
                "audioUrl" to (verse.audioUrl ?: "")
            )
            
            val verseJson = gson.toJson(verseData)
            
            sharedPrefs.edit().apply {
                putString(KEY_CACHED_VERSE, verseJson)
                putString(KEY_CACHE_DATE, getTodayDateString())
                apply()
            }
            
            android.util.Log.d("QuranVerseCache", "Verse cached for ${getTodayDateString()}")
        } catch (e: Exception) {
            android.util.Log.e("QuranVerseCache", "Error caching verse: ${e.message}")
        }
    }
    
    /**
     * Clear the cache (useful for testing or manual refresh)
     */
    fun clearCache() {
        sharedPrefs.edit().clear().apply()
    }
}

