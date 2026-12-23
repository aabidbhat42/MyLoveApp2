package com.example.myloveapp.services

import android.content.Context
import android.util.Log
import com.example.myloveapp.models.QuranData
import com.example.myloveapp.models.QuranSurah
import com.example.myloveapp.models.QuranAyah
import com.example.myloveapp.models.Quran
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Service to load Quran data from local assets file or API
 * 
 * Priority:
 * 1. Try to load from assets/quran_data.json
 * 2. If missing, fetch from API and save locally
 * 3. Cache in internal storage for offline access
 */
class QuranDataLoaderService(private val context: Context) {
    
    companion object {
        private const val TAG = "QuranDataLoader"
        private const val ASSETS_FILE = "quran_data.json"
        private const val CACHE_FILE = "quran_data_cache.json"
        // Use endpoint as specified by user: /quran/en.asad
        // This returns English translation. Arabic may need to be fetched separately or combined.
        private const val API_URL = "https://api.alquran.cloud/v1/quran/en.sahih"
        private const val ARABIC_API_URL = "https://api.alquran.cloud/v1/quran/quran-uthmani"
        private const val BASE_URL = "https://api.alquran.cloud/v1"
    }
    
    private val gson = Gson()
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS) // Longer timeout for large file
        .build()
    
    /**
     * Load complete Quran data
     * Tries assets first, then cache, then API
     */
    suspend fun loadQuranData(): QuranData? = withContext(Dispatchers.IO) {
        try {
            // Step 1: Try to load from assets
            try {
                val assetsData = loadFromAssets()
                if (assetsData != null) {
                    Log.d(TAG, "Loaded Quran data from assets")
                    return@withContext assetsData
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load from assets: ${e.message}")
            }
            
            // Step 2: Try to load from cache
            try {
                val cacheData = loadFromCache()
                if (cacheData != null) {
                    Log.d(TAG, "Loaded Quran data from cache")
                    return@withContext cacheData
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to load from cache: ${e.message}")
            }
            
            // Step 3: Fetch from API and save
            Log.d(TAG, "Fetching Quran data from API...")
            val apiData = fetchFromAPI()
            if (apiData != null) {
                // Save to cache for future use
                saveToCache(apiData)
                Log.d(TAG, "Loaded Quran data from API and cached")
                return@withContext apiData
            }
            
            Log.e(TAG, "Failed to load Quran data from all sources")
            return@withContext null
            
        } catch (e: Exception) {
            Log.e(TAG, "Error loading Quran data: ${e.message}", e)
            return@withContext null
        }
    }
    
    /**
     * Load Quran data from assets folder
     */
    private suspend fun loadFromAssets(): QuranData? = withContext(Dispatchers.IO) {
        try {
            val inputStream = context.assets.open(ASSETS_FILE)
            val jsonString = inputStream.bufferedReader().use { it.readText() }
            return@withContext gson.fromJson(jsonString, QuranData::class.java)
        } catch (e: IOException) {
            Log.w(TAG, "Assets file not found: ${e.message}")
            return@withContext null
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing assets file: ${e.message}", e)
            return@withContext null
        }
    }
    
    /**
     * Load Quran data from internal cache file
     */
    private suspend fun loadFromCache(): QuranData? = withContext(Dispatchers.IO) {
        try {
            val cacheFile = File(context.filesDir, CACHE_FILE)
            if (!cacheFile.exists()) {
                return@withContext null
            }
            
            val jsonString = cacheFile.readText()
            return@withContext gson.fromJson(jsonString, QuranData::class.java)
        } catch (e: Exception) {
            Log.e(TAG, "Error loading from cache: ${e.message}", e)
            return@withContext null
        }
    }
    
    /**
     * Fetch complete Quran data from API
     * API: https://api.alquran.cloud/v1/quran/en.asad
     * Also fetches Arabic text separately and combines them
     */
    private suspend fun fetchFromAPI(): QuranData? = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Fetching English translation from API...")
            val englishRequest = Request.Builder()
                .url(API_URL)
                .get()
                .build()
            
            val englishResponse = okHttpClient.newCall(englishRequest).execute()
            val englishBody = englishResponse.body?.string()
            
            if (!englishResponse.isSuccessful || englishBody == null) {
                Log.e(TAG, "Failed to fetch English from API: HTTP ${englishResponse.code}")
                return@withContext null
            }
            
            Log.d(TAG, "Fetching Arabic text from API...")
            // Also fetch Arabic text
            val arabicRequest = Request.Builder()
                .url(ARABIC_API_URL)
                .get()
                .build()
            
            val arabicResponse = okHttpClient.newCall(arabicRequest).execute()
            val arabicBody = arabicResponse.body?.string()
            
            if (!arabicResponse.isSuccessful || arabicBody == null) {
                Log.e(TAG, "Arabic Uthmani edition unavailable: HTTP ${arabicResponse.code}")
                // Never display a translation as if it were Arabic Quran text.
                return@withContext null
            }
            
            // Parse combined Arabic and English data
            return@withContext parseManualApiResponse(englishBody, arabicBody)
            
        } catch (e: java.net.UnknownHostException) {
            Log.e(TAG, "No internet connection: ${e.message}")
            return@withContext null
        } catch (e: Exception) {
            Log.e(TAG, "Error fetching from API: ${e.message}", e)
            return@withContext null
        }
    }
    
    /**
     * Save Quran data to internal cache for offline access
     */
    private suspend fun saveToCache(quranData: QuranData) = withContext(Dispatchers.IO) {
        try {
            val cacheFile = File(context.filesDir, CACHE_FILE)
            val jsonString = gson.toJson(quranData)
            cacheFile.writeText(jsonString)
            Log.d(TAG, "Saved Quran data to cache: ${cacheFile.absolutePath}")
        } catch (e: Exception) {
            Log.e(TAG, "Error saving to cache: ${e.message}", e)
        }
    }
    
    /**
     * Get list of all Surahs from loaded Quran data
     */
    suspend fun getSurahs(): List<QuranSurah> = withContext(Dispatchers.IO) {
        val quranData = loadQuranData()
        return@withContext quranData?.data?.surahs ?: emptyList()
    }
    
    /**
     * Get a specific Surah by number
     */
    suspend fun getSurah(surahNumber: Int): QuranSurah? = withContext(Dispatchers.IO) {
        val quranData = loadQuranData()
        return@withContext quranData?.data?.surahs?.find { it.number == surahNumber }
    }
    
    /**
     * Check if Quran data is available
     */
    suspend fun isDataAvailable(): Boolean = withContext(Dispatchers.IO) {
        return@withContext loadQuranData() != null
    }
    
    /**
     * Parse API response manually to handle editions structure
     * Combines Arabic text from quran-uthmani with English translation from en.asad
     * 
     * @param englishBody JSON response from /quran/en.asad (English translation)
     * @param arabicBody JSON response from /quran/quran-uthmani (Arabic text), can be null
     */
    private fun parseManualApiResponse(englishBody: String, arabicBody: String? = null): QuranData? {
        try {
            // Parse English response
            val englishMap = gson.fromJson(englishBody, Map::class.java) as? Map<*, *>
                ?: return null
            
            // Parse Arabic response if available
            val arabicMap = arabicBody?.let {
                gson.fromJson(it, Map::class.java) as? Map<*, *>
            }
            
            val responseMap = englishMap // Use English as primary structure
            
            val code = when (val codeVal = responseMap["code"]) {
                is Int -> codeVal
                is Double -> codeVal.toInt()
                else -> return null
            }
            
            val status = responseMap["status"] as? String ?: ""
            
            if (code != 200) {
                Log.e(TAG, "API returned error: code=$code, status=$status")
                return null
            }
            
            val dataMap = responseMap["data"] as? Map<*, *> ?: return null
            val surahsList = dataMap["surahs"] as? List<*> ?: return null
            
            val surahs = mutableListOf<QuranSurah>()
            
            for (surahItem in surahsList) {
                val surahMap = surahItem as? Map<*, *> ?: continue
                
                val number = (surahMap["number"] as? Double)?.toInt() ?: continue
                val name = surahMap["name"] as? String ?: ""
                val englishName = surahMap["englishName"] as? String ?: ""
                val englishNameTranslation = surahMap["englishNameTranslation"] as? String ?: ""
                val numberOfAyahs = (surahMap["numberOfAyahs"] as? Double)?.toInt() ?: 0
                val revelationType = surahMap["revelationType"] as? String ?: ""
                val revelationOrder = (surahMap["revelationOrder"] as? Double)?.toInt() ?: 0
                
                // Get corresponding Arabic surah if available
                val arabicSurahMap = if (arabicMap != null) {
                    val arabicDataMap = arabicMap["data"] as? Map<*, *>
                    val arabicSurahsList = arabicDataMap?.get("surahs") as? List<*>
                    arabicSurahsList?.find { surahItem ->
                        val s = surahItem as? Map<*, *>
                        (s?.get("number") as? Double)?.toInt() == number
                    } as? Map<*, *>
                } else null
                
                // Get ayahs - try different structures
                // For /quran/en.asad, ayahs should be directly in surah
                // For /quran/quran-uthmani, ayahs should also be directly in surah
                val englishAyahsList = surahMap["ayahs"] as? List<*> ?: emptyList<Any>()
                
                val arabicAyahsList = arabicSurahMap?.get("ayahs") as? List<*> ?: return null
                if (englishAyahsList.size != numberOfAyahs || arabicAyahsList.size != numberOfAyahs) {
                    Log.e(TAG, "Ayah count mismatch for Surah " + number)
                    return null
                }

                val ayahs = mutableListOf<QuranAyah>()
                
                // Combine Arabic and English ayahs
                // Use English list as primary (since that's what /quran/en.asad returns)
                for ((index, englishAyahItem) in englishAyahsList.withIndex()) {
                    val englishAyahMap = englishAyahItem as? Map<*, *> ?: continue
                    
                    val ayahNumber = (englishAyahMap["number"] as? Double)?.toInt() ?: continue
                    val ayahNumberInSurah = (englishAyahMap["numberInSurah"] as? Double)?.toInt() ?: continue
                    
                    // Get English translation
                    val englishTranslation = englishAyahMap["text"] as? String
                    
                    // Get Arabic text from corresponding Arabic ayah (if available)
                    var arabicText = ""
                    if (arabicAyahsList != null && index < arabicAyahsList.size) {
                        val arabicAyahMap = arabicAyahsList[index] as? Map<*, *>
                        val arabicAyahNumber = (arabicAyahMap?.get("numberInSurah") as? Number)?.toInt()
                        if (arabicAyahNumber != ayahNumberInSurah) {
                            Log.e(TAG, "Arabic/translation ayah order mismatch in Surah " + number)
                            return null
                        }
                        arabicText = arabicAyahMap?.get("text") as? String ?: ""
                    }
                    
                    // If no Arabic from separate API call, try to get from English response
                    // (some endpoints may include Arabic)
                    if (arabicText.isEmpty()) {
                        arabicText = englishAyahMap["textArabic"] as? String
                            ?: englishAyahMap["arabic"] as? String
                            ?: ""
                    }
                    if (arabicText.isBlank() || englishTranslation.isNullOrBlank()) {
                        Log.e(TAG, "Missing Arabic text or translation in Surah " + number + ", ayah " + ayahNumberInSurah)
                        return null
                    }
                    
                    // Use the global ayah number for the verified AlQuran Cloud recitation URL.
                    val globalAyahNumber = (arabicAyahMap["number"] as? Number)?.toInt()
                    val audioObject = arabicAyahMap["audio"] as? Map<*, *>
                    val audio = (audioObject?.get("audio") as? String)
                        ?: (arabicAyahMap["audio"] as? String)
                        ?: globalAyahNumber?.takeIf { it > 0 }?.let {
                            "https://cdn.islamic.network/quran/audio/128/ar.alafasy/${it}.mp3"
                        }
                    
                    // Get metadata from Arabic ayah if available, otherwise from English
                    val sourceAyahMap = if (arabicAyahsList != null && index < arabicAyahsList.size) {
                        arabicAyahsList[index] as? Map<*, *>
                    } else {
                        englishAyahMap
                    }
                    
                    val juz = (sourceAyahMap?.get("juz") as? Double)?.toInt()
                    val manzil = (sourceAyahMap?.get("manzil") as? Double)?.toInt()
                    val page = (sourceAyahMap?.get("page") as? Double)?.toInt()
                    val ruku = (sourceAyahMap?.get("ruku") as? Double)?.toInt()
                    val hizbQuarter = (sourceAyahMap?.get("hizbQuarter") as? Double)?.toInt()
                    val sajda = sourceAyahMap?.get("sajda") as? Boolean
                    
                    ayahs.add(
                        QuranAyah(
                            number = ayahNumber,
                            numberInSurah = ayahNumberInSurah,
                            text = arabicText,
                            translation = englishTranslation,
                            audio = audio,
                            juz = juz,
                            manzil = manzil,
                            page = page,
                            ruku = ruku,
                            hizbQuarter = hizbQuarter,
                            sajda = sajda
                        )
                    )
                }
                
                surahs.add(
                    QuranSurah(
                        number = number,
                        name = name,
                        englishName = englishName,
                        englishNameTranslation = englishNameTranslation,
                        numberOfAyahs = numberOfAyahs,
                        revelationType = revelationType,
                        revelationOrder = revelationOrder,
                        ayahs = ayahs
                    )
                )
            }
            
            val totalAyahs = surahs.sumOf { it.ayahs.size }
            if (surahs.size != 114 || totalAyahs != 6236) {
                Log.e(TAG, "Incomplete Quran payload: " + surahs.size + " surahs, " + totalAyahs + " ayahs")
                return null
            }
            Log.d(TAG, "Validated complete Quran: " + surahs.size + " surahs, " + totalAyahs + " ayahs")
            
            return QuranData(
                code = code,
                status = status,
                data = Quran(surahs = surahs)
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error in manual parsing: ${e.message}", e)
            e.printStackTrace()
            return null
        }
    }
}

