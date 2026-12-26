package com.example.myloveapp.ui.islam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.services.PrayerTimeService
import com.example.myloveapp.services.QuranService
import com.example.myloveapp.services.QuranVerseCache
import com.example.myloveapp.services.RomanUrduTranslationService
import com.example.myloveapp.services.TranslationPreferenceRepository
import com.example.myloveapp.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class IslamUiState(
    val dailyVerse: QuranService.QuranVerse? = null,
    val prayerTimes: List<PrayerTimeService.PrayerTime> = emptyList(),
    val isLoadingVerse: Boolean = false,
    val isLoadingPrayers: Boolean = false,
    val prayerError: String? = null,
    val error: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val prayerCity: String = "Srinagar",
    val prayerCountry: String = "India",
    val translationLanguage: String = TranslationPreferenceRepository.LANGUAGE_ENGLISH, // "english" or "roman_urdu"
    val displayedTranslation: String = "" // The actual translation text to display
)

class IslamViewModel(
    private val quranService: QuranService,
    private val prayerTimeService: PrayerTimeService,
    private val verseCache: QuranVerseCache,
    private val romanUrduService: RomanUrduTranslationService,
    private val translationPreference: TranslationPreferenceRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(
        IslamUiState(
            translationLanguage = translationPreference.getTranslationLanguage(),
            prayerCity = notificationRepository.getPrayerLocation().first,
            prayerCountry = notificationRepository.getPrayerLocation().second
        )
    )
    val uiState: StateFlow<IslamUiState> = _uiState
    
    init {
        loadDailyVerse()  // Load verse (from cache or API)
        loadPrayerTimes()
        // Note: updateDisplayedTranslation() will be called after verse is loaded
    }
    
    /**
     * Update the displayed translation text based on current language preference
     * If preference is Roman Urdu, fetch from local JSON file
     * If preference is English, use the API-provided English translation
     */
    private suspend fun updateDisplayedTranslation() {
        val verse = _uiState.value.dailyVerse ?: return
        
        val translationText = if (_uiState.value.translationLanguage == TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU) {
            // Fetch Roman Urdu translation from local JSON
            romanUrduService.getTranslation(verse.surahNumber, verse.ayahNumber)
                ?: verse.englishTranslation // Fallback to English if Roman Urdu not found
        } else {
            // Use English translation from API
            verse.englishTranslation
        }
        
        _uiState.value = _uiState.value.copy(displayedTranslation = translationText)
    }
    
    /**
     * Load daily verse - checks cache first, then fetches from API if needed
     * 
     * Flow:
     * 1. Check if cached verse exists for today
     * 2. If yes, display cached verse immediately
     * 3. If no, fetch from API and cache the result
     * 4. If API fails, try to show cached verse (even if from previous day) as fallback
     * 5. If everything fails, show error message with retry option
     */
    fun loadDailyVerse() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingVerse = true, error = null)
            
            try {
                // Step 1: Check if we have a valid cached verse for today
                if (verseCache.hasValidCache()) {
                    val cachedVerse = verseCache.getCachedVerse()
                    if (cachedVerse != null) {
                        android.util.Log.d("IslamViewModel", "Loading cached verse for today")
                        _uiState.value = _uiState.value.copy(
                            dailyVerse = cachedVerse,
                            isLoadingVerse = false
                        )
                        updateDisplayedTranslation() // Update translation text
                        return@launch
                    }
                }
                
                // Step 2: No valid cache, fetch new verse from API
                android.util.Log.d("IslamViewModel", "No cache found, fetching from API...")
                val verse = quranService.getRandomVerse()
                
                if (verse != null) {
                    // Step 3: Cache the new verse for today
                    verseCache.cacheVerse(verse)
                    android.util.Log.d("IslamViewModel", "Verse fetched and cached successfully")
                    _uiState.value = _uiState.value.copy(
                        dailyVerse = verse,
                        isLoadingVerse = false
                    )
                    updateDisplayedTranslation() // Update translation text
                } else {
                    // Step 4: API fetch failed, try to show any cached verse as fallback
                    android.util.Log.w("IslamViewModel", "API fetch failed, checking for cached verse...")
                    val cachedVerse = verseCache.getCachedVerse()
                    
                    if (cachedVerse != null) {
                        // Show cached verse even if from previous day
                        _uiState.value = _uiState.value.copy(
                            dailyVerse = cachedVerse,
                            isLoadingVerse = false,
                            error = "Using cached verse. Unable to load new verse. Please check your connection."
                        )
                        updateDisplayedTranslation() // Update translation text
                    } else {
                        // No cache available, show error
                        _uiState.value = _uiState.value.copy(
                            dailyVerse = null,
                            isLoadingVerse = false,
                            error = "Unable to load verse. Please check your internet connection."
                        )
                    }
                }
            } catch (e: java.net.UnknownHostException) {
                // No internet connection
                android.util.Log.e("IslamViewModel", "No internet connection", e)
                val cachedVerse = verseCache.getCachedVerse()
                if (cachedVerse != null) {
                    _uiState.value = _uiState.value.copy(
                        dailyVerse = cachedVerse,
                        isLoadingVerse = false,
                        error = "Using cached verse. No internet connection."
                    )
                    updateDisplayedTranslation() // Update translation text
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoadingVerse = false,
                        error = "Unable to load verse. Please check your internet connection."
                    )
                }
            } catch (e: java.net.SocketTimeoutException) {
                // Request timeout
                android.util.Log.e("IslamViewModel", "Request timeout", e)
                val cachedVerse = verseCache.getCachedVerse()
                if (cachedVerse != null) {
                    _uiState.value = _uiState.value.copy(
                        dailyVerse = cachedVerse,
                        isLoadingVerse = false,
                        error = "Using cached verse. Request timed out."
                    )
                    updateDisplayedTranslation() // Update translation text
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoadingVerse = false,
                        error = "Request timed out. Please try again."
                    )
                }
            } catch (e: Exception) {
                // Other unexpected errors
                android.util.Log.e("IslamViewModel", "Error loading verse", e)
                val cachedVerse = verseCache.getCachedVerse()
                if (cachedVerse != null) {
                    _uiState.value = _uiState.value.copy(
                        dailyVerse = cachedVerse,
                        isLoadingVerse = false,
                        error = "Using cached verse. Error: ${e.message}"
                    )
                    updateDisplayedTranslation() // Update translation text
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoadingVerse = false,
                        error = "Failed to load verse: ${e.message}"
                    )
                }
            }
        }
    }
    
    /**
     * Refresh daily verse - forces a new fetch from API and updates cache
     * This is called when user taps the "Refresh" button
     */
    fun refreshDailyVerse() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingVerse = true, error = null)
            
            try {
                android.util.Log.d("IslamViewModel", "Refreshing verse - clearing cache and fetching new one...")
                
                // Clear cache to force fresh fetch
                verseCache.clearCache()
                
                // Fetch new verse from API
                val verse = quranService.getRandomVerse()
                
                if (verse != null) {
                    // Cache the new verse for today
                    verseCache.cacheVerse(verse)
                    android.util.Log.d("IslamViewModel", "Verse refreshed successfully")
                    _uiState.value = _uiState.value.copy(
                        dailyVerse = verse,
                        isLoadingVerse = false
                    )
                    updateDisplayedTranslation() // Update translation text
                } else {
                    // Fetch failed, show error with retry option
                    android.util.Log.e("IslamViewModel", "Failed to refresh verse from API")
                    _uiState.value = _uiState.value.copy(
                        isLoadingVerse = false,
                        error = "Unable to load verse. Please check your connection and try again."
                    )
                }
            } catch (e: java.net.UnknownHostException) {
                android.util.Log.e("IslamViewModel", "No internet during refresh", e)
                _uiState.value = _uiState.value.copy(
                    isLoadingVerse = false,
                    error = "Unable to load verse. Please check your internet connection."
                )
            } catch (e: java.net.SocketTimeoutException) {
                android.util.Log.e("IslamViewModel", "Timeout during refresh", e)
                _uiState.value = _uiState.value.copy(
                    isLoadingVerse = false,
                    error = "Request timed out. Please try again."
                )
            } catch (e: Exception) {
                android.util.Log.e("IslamViewModel", "Error refreshing verse", e)
                _uiState.value = _uiState.value.copy(
                    isLoadingVerse = false,
                    error = "Failed to refresh verse: ${e.message}"
                )
            }
        }
    }
    
    fun loadPrayerTimes() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoadingPrayers = true,
                prayerError = null,
                prayerTimes = emptyList()
            )
            try {
                val location = notificationRepository.getPrayerLocation()
                val prayers = prayerTimeService.getPrayerTimesForCity(
                    city = location.first,
                    country = location.second,
                    method = notificationRepository.getPrayerCalculationMethod(),
                    school = notificationRepository.getPrayerSchool()
                )
                _uiState.value = _uiState.value.copy(
                    prayerTimes = prayers,
                    prayerCity = location.first,
                    prayerCountry = location.second,
                    isLoadingPrayers = false,
                    prayerError = if (prayers.isEmpty()) {
                        "Prayer times could not be retrieved for ${location.first}, ${location.second}. Check the location and internet connection, then retry."
                    } else null
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingPrayers = false,
                    prayerError = "Failed to load prayer times. Check your connection and retry."
                )
            }
        }
    }
    
    fun setLocation(city: String, country: String) {
        notificationRepository.savePrayerLocation(city, country)
        _uiState.value = _uiState.value.copy(prayerCity = city.trim(), prayerCountry = country.trim())
        loadPrayerTimes()
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    /**
     * Toggle translation language between English and Roman Urdu
     * Saves preference to SharedPreferences and updates displayed translation
     */
    fun toggleTranslationLanguage() {
        val newLanguage = if (_uiState.value.translationLanguage == TranslationPreferenceRepository.LANGUAGE_ENGLISH) {
            TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU
        } else {
            TranslationPreferenceRepository.LANGUAGE_ENGLISH
        }
        
        // Save preference
        translationPreference.setTranslationLanguage(newLanguage)
        
        // Update state
        _uiState.value = _uiState.value.copy(translationLanguage = newLanguage)
        
        // Update displayed translation
        viewModelScope.launch {
            updateDisplayedTranslation()
        }
    }
    
    /**
     * Set translation language explicitly
     */
    fun setTranslationLanguage(language: String) {
        translationPreference.setTranslationLanguage(language)
        _uiState.value = _uiState.value.copy(translationLanguage = language)
        
        viewModelScope.launch {
            updateDisplayedTranslation()
        }
    }
}

