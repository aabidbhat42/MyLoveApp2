package com.example.myloveapp.models

import com.google.gson.annotations.SerializedName

/**
 * Root data model for the complete Quran
 * Matches the structure from https://api.alquran.cloud/v1/quran/en.asad
 */
data class QuranData(
    val code: Int,
    val status: String,
    val data: Quran?
)

/**
 * Complete Quran containing all 114 Surahs
 */
data class Quran(
    val surahs: List<QuranSurah>
)

/**
 * Surah data model from API response
 * Contains all ayahs with Arabic text and translations
 */
data class QuranSurah(
    val number: Int,
    val name: String,
    @SerializedName("englishName")
    val englishName: String,
    @SerializedName("englishNameTranslation")
    val englishNameTranslation: String,
    @SerializedName("numberOfAyahs")
    val numberOfAyahs: Int,
    @SerializedName("revelationType")
    val revelationType: String,
    @SerializedName("revelationOrder")
    val revelationOrder: Int,
    val ayahs: List<QuranAyah>
)

/**
 * Individual Ayah (verse) data model
 * Contains Arabic text, translation, and audio URL
 * 
 * Note: The API endpoint /quran/en.asad returns ayahs where:
 * - `text` contains Arabic text
 * - Translation may be in a separate nested structure or directly in the ayah
 */
data class QuranAyah(
    val number: Int,
    @SerializedName("numberInSurah")
    val numberInSurah: Int,
    val text: String, // Arabic text
    val translation: String? = null, // English translation
    val audio: String? = null, // Audio URL (may be nested in audio object)
    val juz: Int? = null,
    val manzil: Int? = null,
    val page: Int? = null,
    val ruku: Int? = null,
    @SerializedName("hizbQuarter")
    val hizbQuarter: Int? = null,
    val sajda: Boolean? = null
)

