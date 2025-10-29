package com.example.myloveapp.services

import android.content.Context
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Service to load and provide Roman Urdu translations for Quran verses
 * Translations are stored in a local JSON file in the assets folder
 * 
 * JSON structure: { "1:1": "Translation text", "1:2": "Translation text", ... }
 */
class RomanUrduTranslationService(private val context: Context) {
    
    companion object {
        private const val TAG = "RomanUrduService"
        private const val TRANSLATIONS_FILE = "roman_urdu_translations.json"
    }
    
    private val gson = Gson()
    private var translationsCache: Map<String, String>? = null
    
    /**
     * Load translations from assets JSON file
     * Uses caching to avoid reloading on every request
     */
    suspend fun loadTranslations(): Map<String, String> = withContext(Dispatchers.IO) {
        // Return cached translations if available
        if (translationsCache != null) {
            return@withContext translationsCache!!
        }
        
        try {
            // Read the JSON file from assets
            val inputStream = context.assets.open(TRANSLATIONS_FILE)
            val jsonString = inputStream.bufferedReader().use { it.readText() }
            
            // Parse JSON to Map
            @Suppress("UNCHECKED_CAST")
            val translations = gson.fromJson(jsonString, Map::class.java) as? Map<String, String>
                ?: emptyMap()
            
            // Cache the translations
            translationsCache = translations
            
            Log.d(TAG, "Loaded ${translations.size} Roman Urdu translations from assets")
            return@withContext translations
            
        } catch (e: IOException) {
            Log.e(TAG, "Error reading translations file: ${e.message}", e)
            return@withContext emptyMap()
        } catch (e: JsonSyntaxException) {
            Log.e(TAG, "Error parsing translations JSON: ${e.message}", e)
            return@withContext emptyMap()
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error loading translations: ${e.message}", e)
            return@withContext emptyMap()
        }
    }
    
    /**
     * Get Roman Urdu translation for a specific verse
     * @param surahNumber Surah number (1-114)
     * @param ayahNumber Ayah number within the surah
     * @return Roman Urdu translation text, or null if not found
     */
    suspend fun getTranslation(surahNumber: Int, ayahNumber: Int): String? {
        // Load translations if not cached
        val translations = loadTranslations()
        
        // Create key in format "surah:ayah" (e.g., "1:1", "2:255")
        val key = "$surahNumber:$ayahNumber"
        
        return translations[key]
    }
    
    /**
     * Check if translation exists for a verse
     */
    suspend fun hasTranslation(surahNumber: Int, ayahNumber: Int): Boolean {
        val translation = getTranslation(surahNumber, ayahNumber)
        return !translation.isNullOrEmpty()
    }
    
    /**
     * Clear the cache (useful for testing or reloading)
     */
    fun clearCache() {
        translationsCache = null
    }
}

