package com.example.myloveapp.services

import android.content.Context
import android.content.SharedPreferences

/**
 * Repository to manage translation language preference
 * Stores user's preference for English or Roman Urdu translation
 */
class TranslationPreferenceRepository(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "TranslationPreferences"
        private const val KEY_TRANSLATION_LANGUAGE = "translation_language"
        
        // Language options
        const val LANGUAGE_ENGLISH = "english"
        const val LANGUAGE_ROMAN_URDU = "roman_urdu"
    }
    
    private val sharedPrefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    /**
     * Get the current translation language preference
     * @return "english" or "roman_urdu", defaults to "english"
     */
    fun getTranslationLanguage(): String {
        return sharedPrefs.getString(KEY_TRANSLATION_LANGUAGE, LANGUAGE_ENGLISH) ?: LANGUAGE_ENGLISH
    }
    
    /**
     * Set the translation language preference
     * @param language "english" or "roman_urdu"
     */
    fun setTranslationLanguage(language: String) {
        sharedPrefs.edit()
            .putString(KEY_TRANSLATION_LANGUAGE, language)
            .apply()
    }
    
    /**
     * Check if current preference is English
     */
    fun isEnglish(): Boolean {
        return getTranslationLanguage() == LANGUAGE_ENGLISH
    }
    
    /**
     * Check if current preference is Roman Urdu
     */
    fun isRomanUrdu(): Boolean {
        return getTranslationLanguage() == LANGUAGE_ROMAN_URDU
    }
}

