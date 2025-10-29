package com.example.myloveapp.models

/**
 * Data model representing a Surah (Chapter) of the Quran
 * 
 * Properties:
 * @param number Surah number (1-114)
 * @param name Arabic name of the Surah
 * @param englishName English name of the Surah
 * @param englishNameTranslation English translation of the name
 * @param numberOfAyahs Total number of ayahs (verses) in the surah
 * @param revelationType "Meccan" or "Medinan"
 * @param revelationOrder Order of revelation
 */
data class Surah(
    val number: Int,
    val name: String,
    val englishName: String,
    val englishNameTranslation: String = "",
    val numberOfAyahs: Int = 0,
    val revelationType: String = "", // "Meccan" or "Medinan"
    val revelationOrder: Int = 0
)

