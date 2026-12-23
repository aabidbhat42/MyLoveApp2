package com.example.myloveapp.services

import android.util.Log
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Service to fetch Quran verses from Al-Quran Cloud API
 * API: https://alquran.cloud/api
 */
class QuranService {
    
    companion object {
        private const val BASE_URL = "https://api.alquran.cloud/v1"
        private const val TAG = "QuranService"
    }
    
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    
    private val gson = Gson()
    
    data class QuranResponse(
        val code: Int,
        val status: String,
        val data: QuranData?
    )
    
    data class QuranData(
        val number: Int?,
        val name: String?,
        val englishName: String?,
        val ayahs: List<Ayah>?
    )
    
    data class Ayah(
        val number: Int?,
        val text: String?,
        val numberInSurah: Int?,
        val juz: Int?,
        val manzil: Int?,
        val page: Int?,
        val ruku: Int?,
        val hizbQuarter: Int?,
        val sajda: Boolean?
    )
    
    data class QuranVerse(
        val surahNumber: Int,
        val surahName: String,
        val surahNameEnglish: String,
        val ayahNumber: Int,
        val arabicText: String,
        val englishTranslation: String = "",
        val transliteration: String = "",
        val audioUrl: String? = null  // Audio recitation URL from API
    )
    
    /**
     * Get a random verse from the Quran using the official random ayah endpoint
     * API: https://api.alquran.cloud/v1/ayah/random
     * 
     * Response structure:
     * {
     *   "code": 200,
     *   "status": "OK",
     *   "data": {
     *     "number": 500,
     *     "text": "Arabic text",
     *     "numberInSurah": 5,
     *     "surah": {
     *       "number": 1,
     *       "name": "الفاتحة",
     *       "englishName": "Al-Fatiha"
     *     },
     *     "edition": { "text": "English translation" },
     *     "audio": { "audio": "audio_url" }
     *   }
     * }
     * 
     * Returns QuranVerse with Arabic text, English translation, and audio URL
     */
    suspend fun getRandomVerse(): QuranVerse? = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Fetching random ayah from API...")
            
            // Use the official random ayah endpoint
            val randomAyahUrl = "$BASE_URL/ayah/random"
            val request = Request.Builder()
                .url(randomAyahUrl)
                .get()
                .build()
            
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()
            
            if (!response.isSuccessful) {
                Log.e(TAG, "Failed to fetch random ayah: HTTP ${response.code}, Body: $responseBody")
                return@withContext null
            }
            
            if (responseBody == null) {
                Log.e(TAG, "Empty response body from API")
                return@withContext null
            }
            
            Log.d(TAG, "API Response received, parsing...")
            
            // Parse the response using Gson
            val responseData = gson.fromJson(responseBody, Map::class.java) as? Map<*, *>
                ?: run {
                    Log.e(TAG, "Failed to parse response as Map")
                    return@withContext null
                }
            
            // Check API response code (handle both Int and Double)
            val code = when (val codeValue = responseData["code"]) {
                is Int -> codeValue
                is Double -> codeValue.toInt()
                else -> null
            }
            
            if (code != 200) {
                val status = responseData["status"] as? String ?: "Unknown"
                Log.e(TAG, "API returned error: code=$code, status=$status")
                return@withContext null
            }
            
            // Get the ayah data
            val ayahData = responseData["data"] as? Map<*, *>
                ?: run {
                    Log.e(TAG, "No 'data' field in response")
                    return@withContext null
                }
            
            // Extract surah information
            val surahData = ayahData["surah"] as? Map<*, *>
                ?: run {
                    Log.e(TAG, "No 'surah' field in ayah data")
                    return@withContext null
                }
            
            // Extract surah number (handle both Int and Double)
            val surahNumberValue = surahData["number"]
            val surahNumber = when (surahNumberValue) {
                is Int -> surahNumberValue
                is Double -> surahNumberValue.toInt()
                else -> {
                    Log.e(TAG, "Invalid surah number type: ${surahNumberValue?.javaClass}")
                    return@withContext null
                }
            }
            
            val surahName = surahData["name"] as? String ?: ""
            val surahNameEnglish = surahData["englishName"] as? String ?: ""
            
            if (surahName.isEmpty() && surahNameEnglish.isEmpty()) {
                Log.w(TAG, "Both surah names are empty")
            }
            
            // The API's global ayah number is used by the recitation CDN.
            val globalAyahNumber = (ayahData["number"] as? Number)?.toInt()

            // Extract ayah information
            val ayahNumberValue = ayahData["numberInSurah"]
            val ayahNumber = when (ayahNumberValue) {
                is Int -> ayahNumberValue
                is Double -> ayahNumberValue.toInt()
                else -> {
                    Log.e(TAG, "Invalid ayah number type: ${ayahNumberValue?.javaClass}")
                    return@withContext null
                }
            }
            
            // Extract Arabic text
            val arabicText = ayahData["text"] as? String ?: ""
            
            if (arabicText.isEmpty()) {
                Log.e(TAG, "Arabic text is empty")
                return@withContext null
            }
            
            Log.d(TAG, "Successfully parsed ayah: $surahNameEnglish:$ayahNumber")
            
            // Get English translation - try multiple sources for reliability
            var englishText = ""
            try {
                // First, check if translation is in the random response
                val editionData = ayahData["edition"] as? Map<*, *>
                englishText = editionData?.get("text") as? String ?: ""
                
                // If no translation in random response, fetch it separately using multiple editions
                if (englishText.isEmpty()) {
                    Log.d(TAG, "No translation in response, fetching separately...")
                    
                    // Try multiple translation editions for better reliability
                    val translationEditions = listOf(
                        "en.sahih",      // Sahih International (most popular)
                        "en.asad",       // Asad translation
                        "en.pickthall",  // Pickthall translation
                        "en.yusufali"    // Yusuf Ali translation
                    )
                    
                    // Try each edition until we get a translation
                    for (edition in translationEditions) {
                        if (englishText.isNotEmpty()) break
                        
                        try {
                            val translationUrl = "$BASE_URL/ayah/$surahNumber:$ayahNumber/editions/$edition"
                            val translationRequest = Request.Builder()
                                .url(translationUrl)
                                .get()
                                .build()
                            
                            val translationResponse = okHttpClient.newCall(translationRequest).execute()
                            
                            if (!translationResponse.isSuccessful) {
                                Log.w(TAG, "Translation request failed for $edition: HTTP ${translationResponse.code}")
                                continue
                            }
                            
                            val translationBody = translationResponse.body?.string()
                            
                            if (translationBody != null) {
                                try {
                                    val translationData = gson.fromJson(translationBody, Map::class.java) as? Map<*, *>
                                    val translationAyahData = translationData?.get("data") as? Map<*, *>
                                    
                                    if (translationAyahData == null) {
                                        Log.w(TAG, "Translation response data is null for $edition")
                                        continue
                                    }
                                    
                                    // The editions endpoint can return data in different formats
                                    // Format 1: Direct text field in data
                                    var text = translationAyahData.get("text") as? String ?: ""
                                    
                                    // Format 2: Nested edition format (e.g., "data": { "en.sahih": { "text": "..." } })
                                    if (text.isEmpty()) {
                                        val editionText = translationAyahData.get(edition) as? Map<*, *>
                                        text = editionText?.get("text") as? String ?: ""
                                    }
                                    
                                    // Format 3: Edition data might be at root level
                                    if (text.isEmpty()) {
                                        val editionText = translationData?.get(edition) as? Map<*, *>
                                        text = editionText?.get("text") as? String ?: ""
                                    }
                                    
                                    // Format 4: Check if data is a list (some APIs return arrays)
                                    if (text.isEmpty() && translationAyahData is List<*>) {
                                        val editionMap = (translationAyahData as List<*>).firstOrNull() as? Map<*, *>
                                        text = editionMap?.get("text") as? String ?: ""
                                    }
                                    
                                    if (text.isNotEmpty()) {
                                        // Clean up HTML entities if present
                                        text = text.replace("&quot;", "\"")
                                            .replace("&#39;", "'")
                                            .replace("&amp;", "&")
                                            .replace("&lt;", "<")
                                            .replace("&gt;", ">")
                                        
                                        englishText = text.trim()
                                        Log.d(TAG, "Successfully fetched translation from $edition")
                                        break
                                    } else {
                                        Log.d(TAG, "Translation text is empty for $edition, response structure: ${translationAyahData.keys}")
                                    }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Error parsing translation response for $edition: ${e.message}")
                                    // Continue to next edition
                                }
                            } else {
                                Log.w(TAG, "Translation response body is null for $edition")
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to fetch translation from $edition: ${e.message}")
                            // Continue to next edition
                        }
                    }
                    
                    // If still no translation, try fetching with multiple editions in one request
                    if (englishText.isEmpty()) {
                        try {
                            val translationUrl = "$BASE_URL/ayah/$surahNumber:$ayahNumber/editions/en.sahih,en.asad"
                            val translationRequest = Request.Builder()
                                .url(translationUrl)
                                .get()
                                .build()
                            
                            val translationResponse = okHttpClient.newCall(translationRequest).execute()
                            val translationBody = translationResponse.body?.string()
                            
                            if (translationResponse.isSuccessful && translationBody != null) {
                                val translationData = gson.fromJson(translationBody, Map::class.java) as? Map<*, *>
                                val translationAyahData = translationData?.get("data") as? Map<*, *>
                                
                                // Try both possible structures
                                var text = translationAyahData?.get("text") as? String ?: ""
                                
                                // Try nested edition format
                                if (text.isEmpty()) {
                                    val sahihEdition = translationAyahData?.get("en.sahih") as? Map<*, *>
                                    text = sahihEdition?.get("text") as? String ?: ""
                                    
                                    if (text.isEmpty()) {
                                        val asadEdition = translationAyahData?.get("en.asad") as? Map<*, *>
                                        text = asadEdition?.get("text") as? String ?: ""
                                    }
                                }
                                
                                if (text.isNotEmpty()) {
                                    englishText = text
                                    Log.d(TAG, "Successfully fetched translation from multi-edition endpoint")
                                }
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to fetch translation from multi-edition endpoint: ${e.message}")
                        }
                    }
                }
                
                if (englishText.isEmpty()) {
                    Log.w(TAG, "Could not fetch translation from any source")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching translation: ${e.message}", e)
            }
            
            // Extract audio URL from response
            var audioUrl: String? = null
            try {
                val audioData = ayahData["audio"] as? Map<*, *>
                audioUrl = audioData?.get("audio") as? String
                
                // If no audio URL in response, try alternative endpoints
                if (audioUrl.isNullOrEmpty()) {
                    Log.d(TAG, "No audio URL in response, trying fallback...")
                    // Fallback: construct audio URL or fetch from specific ayah endpoint
                    audioUrl = globalAyahNumber?.takeIf { it > 0 }?.let { "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${it}.mp3" }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not extract audio URL: ${e.message}")
                // Use fallback
                audioUrl = globalAyahNumber?.takeIf { it > 0 }?.let { "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${it}.mp3" }
            }
            
            // Get transliteration if available (optional, non-blocking)
            var transliterationText = ""
            try {
                val transliterationUrl = "$BASE_URL/ayah/$surahNumber:$ayahNumber/editions/en.transliteration"
                val transliterationRequest = Request.Builder()
                    .url(transliterationUrl)
                    .get()
                    .build()
                
                val transliterationResponse = okHttpClient.newCall(transliterationRequest).execute()
                val transliterationBody = transliterationResponse.body?.string()
                
                if (transliterationResponse.isSuccessful && transliterationBody != null) {
                    val transliterationData = gson.fromJson(transliterationBody, Map::class.java) as? Map<*, *>
                    val transliterationAyahData = transliterationData?.get("data") as? Map<*, *>
                    transliterationText = transliterationAyahData?.get("text") as? String ?: ""
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not fetch transliteration: ${e.message}")
                // Transliteration is optional, continue without it
            }
            
            val verse = QuranVerse(
                surahNumber = surahNumber,
                surahName = surahName,
                surahNameEnglish = surahNameEnglish,
                ayahNumber = ayahNumber,
                arabicText = arabicText,
                englishTranslation = englishText,
                transliteration = transliterationText,
                audioUrl = audioUrl
            )
            
            Log.d(TAG, "Successfully created QuranVerse: ${verse.surahNameEnglish}:${verse.ayahNumber}")
            return@withContext verse
            
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "Network error: No internet connection", e)
            return@withContext null
        } catch (e: java.net.SocketTimeoutException) {
            Log.e(TAG, "Network error: Request timeout", e)
            return@withContext null
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error fetching random Quran verse: ${e.message}", e)
            e.printStackTrace()
            return@withContext null
        }
    }
    
    /**
     * Get a specific verse
     */
    suspend fun getVerse(surah: Int, ayah: Int): QuranVerse? = withContext(Dispatchers.IO) {
        try {
            val url = "$BASE_URL/ayah/$surah:$ayah/editions/quran-uthmani,en.asad,en.transliteration"
            val request = Request.Builder()
                .url(url)
                .get()
                .build()
            
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()
            
            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "Failed to fetch verse: HTTP ${response.code}")
                return@withContext null
            }
            
            // Get surah name
            val surahInfoUrl = "$BASE_URL/quran/$surah"
            val surahRequest = Request.Builder().url(surahInfoUrl).get().build()
            val surahResponse = okHttpClient.newCall(surahRequest).execute()
            val surahBody = surahResponse.body?.string()
            val surahData = gson.fromJson(surahBody, QuranResponse::class.java)
            
            val editionsResponse = gson.fromJson(responseBody, Map::class.java)
            val editionsData = editionsResponse["data"] as? Map<*, *>
            
            val arabicText = (editionsData?.get("quran-uthmani") as? Map<*, *>)
                ?.get("text") as? String ?: ""
            
            val englishText = (editionsData?.get("en.asad") as? Map<*, *>)
                ?.get("text") as? String ?: ""
            
            val transliterationText = (editionsData?.get("en.transliteration") as? Map<*, *>)
                ?.get("text") as? String ?: ""
            
            return@withContext QuranVerse(
                surahNumber = surah,
                surahName = surahData.data?.name ?: "",
                surahNameEnglish = surahData.data?.englishName ?: "",
                ayahNumber = ayah,
                arabicText = arabicText,
                englishTranslation = englishText,
                transliteration = transliterationText,
                audioUrl = null  // Specific verses don't include audio URL
            )
            
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching verse: ${e.message}", e)
            return@withContext null
        }
    }
    
    /**
     * Get audio URL for a verse (fallback method if API doesn't provide it)
     */
    fun getAudioUrl(surah: Int, ayah: Int): String {
        // Using quran.com audio API as fallback
        return "https://cdn.islamic.network/quran/audio-surah/128/$surah/$ayah.mp3"
    }
    
    /**
     * Get list of all Surahs from Al-Quran Cloud API
     * API: https://api.alquran.cloud/v1/surah
     * 
     * Returns list of all 114 Surahs with their metadata
     */
    suspend fun getSurahList(): List<com.example.myloveapp.models.Surah> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Fetching surah list from API...")
            
            val surahListUrl = "$BASE_URL/surah"
            val request = Request.Builder()
                .url(surahListUrl)
                .get()
                .build()
            
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()
            
            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "Failed to fetch surah list: HTTP ${response.code}")
                return@withContext emptyList()
            }
            
            val responseData = gson.fromJson(responseBody, Map::class.java) as? Map<*, *>
                ?: return@withContext emptyList()
            
            // Check API response code
            val code = when (val codeValue = responseData["code"]) {
                is Int -> codeValue
                is Double -> codeValue.toInt()
                else -> null
            }
            
            if (code != 200) {
                Log.e(TAG, "API returned error: code=$code")
                return@withContext emptyList()
            }
            
            // Parse surah list from data array
            val surahsData = responseData["data"] as? List<*>
                ?: return@withContext emptyList()
            
            val surahs = mutableListOf<com.example.myloveapp.models.Surah>()
            
            for (surahItem in surahsData) {
                try {
                    val surahMap = surahItem as? Map<*, *> ?: continue
                    
                    val number = when (val num = surahMap["number"]) {
                        is Int -> num
                        is Double -> num.toInt()
                        else -> continue
                    }
                    
                    val name = surahMap["name"] as? String ?: ""
                    val englishName = surahMap["englishName"] as? String ?: ""
                    val englishNameTranslation = surahMap["englishNameTranslation"] as? String ?: ""
                    
                    val numberOfAyahs = when (val ayahs = surahMap["numberOfAyahs"]) {
                        is Int -> ayahs
                        is Double -> ayahs.toInt()
                        else -> 0
                    }
                    
                    val revelationType = surahMap["revelationType"] as? String ?: ""
                    val revelationOrder = when (val order = surahMap["revelationOrder"]) {
                        is Int -> order
                        is Double -> order.toInt()
                        else -> 0
                    }
                    
                    surahs.add(
                        com.example.myloveapp.models.Surah(
                            number = number,
                            name = name,
                            englishName = englishName,
                            englishNameTranslation = englishNameTranslation,
                            numberOfAyahs = numberOfAyahs,
                            revelationType = revelationType,
                            revelationOrder = revelationOrder
                        )
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Error parsing surah item: ${e.message}")
                    continue
                }
            }
            
            Log.d(TAG, "Successfully fetched ${surahs.size} surahs")
            return@withContext surahs
            
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "Network error: No internet connection", e)
            return@withContext emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching surah list: ${e.message}", e)
            return@withContext emptyList()
        }
    }
    
    /**
     * Get all verses of a specific Surah
     * API: https://api.alquran.cloud/v1/surah/{surah_number}
     * 
     * @param surahNumber Surah number (1-114)
     * @return List of QuranVerse objects for all verses in the surah
     */
    suspend fun getSurahVerses(surahNumber: Int): List<QuranVerse> = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Fetching verses for Surah $surahNumber...")
            
            // Fetch surah with Arabic text and English translation
            val surahUrl = "$BASE_URL/surah/$surahNumber/editions/quran-uthmani,en.sahih"
            val request = Request.Builder()
                .url(surahUrl)
                .get()
                .build()
            
            val response = okHttpClient.newCall(request).execute()
            val responseBody = response.body?.string()
            
            if (!response.isSuccessful || responseBody == null) {
                Log.e(TAG, "Failed to fetch surah $surahNumber: HTTP ${response.code}")
                return@withContext emptyList()
            }
            
            val responseData = gson.fromJson(responseBody, Map::class.java) as? Map<*, *>
                ?: return@withContext emptyList()
            
            // Check API response code
            val code = when (val codeValue = responseData["code"]) {
                is Int -> codeValue
                is Double -> codeValue.toInt()
                else -> null
            }
            
            if (code != 200) {
                Log.e(TAG, "API returned error: code=$code")
                return@withContext emptyList()
            }
            
            // Get surah data
            val surahData = responseData["data"] as? Map<*, *>
                ?: return@withContext emptyList()
            
            // Extract surah metadata
            val surahName = surahData["name"] as? String ?: ""
            val surahNameEnglish = surahData["englishName"] as? String ?: ""
            
            // Get editions data (contains both Arabic and English)
            val editions = surahData["edition"] as? Map<*, *>
            val arabicEdition = editions?.get("quran-uthmani") as? Map<*, *>
            val englishEdition = editions?.get("en.sahih") as? Map<*, *>
            
            // Get ayahs from Arabic edition
            val arabicAyahs = arabicEdition?.get("ayahs") as? List<*>
                ?: return@withContext emptyList()
            
            // Get English ayahs
            val englishAyahs = englishEdition?.get("ayahs") as? List<*>
            
            val verses = mutableListOf<QuranVerse>()
            
            // Combine Arabic and English ayahs
            for ((index, arabicAyah) in arabicAyahs.withIndex()) {
                try {
                    val arabicMap = arabicAyah as? Map<*, *> ?: continue
                    
                    val ayahNumber = when (val num = arabicMap["numberInSurah"]) {
                        is Int -> num
                        is Double -> num.toInt()
                        else -> continue
                    }
                    
                    val arabicText = arabicMap["text"] as? String ?: ""
                    
                    // Get English translation for this ayah
                    var englishText = ""
                    if (englishAyahs != null && index < englishAyahs.size) {
                        val englishMap = englishAyahs[index] as? Map<*, *>
                        englishText = englishMap?.get("text") as? String ?: ""
                    }
                    
                    // Try to get audio URL
                    val audioMap = arabicMap["audio"] as? Map<*, *>
                    val audioUrl = audioMap?.get("audio") as? String
                        ?: getAudioUrl(surahNumber, ayahNumber) // Fallback
                    
                    verses.add(
                        QuranVerse(
                            surahNumber = surahNumber,
                            surahName = surahName,
                            surahNameEnglish = surahNameEnglish,
                            ayahNumber = ayahNumber,
                            arabicText = arabicText,
                            englishTranslation = englishText,
                            transliteration = "", // Can be fetched separately if needed
                            audioUrl = audioUrl
                        )
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Error parsing ayah: ${e.message}")
                    continue
                }
            }
            
            Log.d(TAG, "Successfully fetched ${verses.size} verses for Surah $surahNumber")
            return@withContext verses
            
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "Network error: No internet connection", e)
            return@withContext emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching surah verses: ${e.message}", e)
            return@withContext emptyList()
        }
    }
}

