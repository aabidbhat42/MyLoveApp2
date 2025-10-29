package com.example.myloveapp.ui.quran

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.models.QuranSurah
import com.example.myloveapp.services.QuranDataLoaderService
import com.example.myloveapp.services.RomanUrduTranslationService
import com.example.myloveapp.services.TranslationPreferenceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel for Quran reader functionality
 * Manages surah list and verse reading state
 */
data class QuranUiState(
    val surahs: List<QuranSurah> = emptyList(),
    val selectedSurah: QuranSurah? = null,
    val isLoadingSurahs: Boolean = false,
    val isLoadingVerses: Boolean = false,
    val error: String? = null,
    val translationLanguage: String = TranslationPreferenceRepository.LANGUAGE_ENGLISH,
    val isDataAvailable: Boolean = false
)

class QuranViewModel(
    private val dataLoader: QuranDataLoaderService,
    private val romanUrduService: RomanUrduTranslationService,
    private val translationPreference: TranslationPreferenceRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(
        QuranUiState(
            translationLanguage = translationPreference.getTranslationLanguage()
        )
    )
    val uiState: StateFlow<QuranUiState> = _uiState
    
    init {
        loadSurahList()
    }
    
    /**
     * Load list of all 114 Surahs from local JSON or API
     */
    fun loadSurahList() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingSurahs = true, error = null)
            
            try {
                // Check if data is available
                val isAvailable = dataLoader.isDataAvailable()
                
                if (!isAvailable) {
                    _uiState.value = _uiState.value.copy(
                        isLoadingSurahs = false,
                        error = "Qur'an data unavailable. Please connect to the internet to download.",
                        isDataAvailable = false
                    )
                    return@launch
                }
                
                // Load surahs
                val surahs = dataLoader.getSurahs()
                
                if (surahs.isEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        isLoadingSurahs = false,
                        error = "No surahs found in data. Please check your connection.",
                        isDataAvailable = false
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        surahs = surahs,
                        isLoadingSurahs = false,
                        isDataAvailable = true
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("QuranViewModel", "Error loading surah list: ${e.message}", e)
                _uiState.value = _uiState.value.copy(
                    isLoadingSurahs = false,
                    error = "Failed to load surah list: ${e.message}",
                    isDataAvailable = false
                )
            }
        }
    }
    
    /**
     * Load a specific Surah (which includes all its verses)
     * @param surahNumber The surah number (1-114)
     */
    fun loadSurah(surahNumber: Int) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                isLoadingVerses = true,
                error = null
            )
            
            try {
                val surah = dataLoader.getSurah(surahNumber)
                
                if (surah == null) {
                    _uiState.value = _uiState.value.copy(
                        isLoadingVerses = false,
                        error = "Unable to load surah. Please check your connection."
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        selectedSurah = surah,
                        isLoadingVerses = false
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("QuranViewModel", "Error loading surah: ${e.message}", e)
                _uiState.value = _uiState.value.copy(
                    isLoadingVerses = false,
                    error = "Failed to load surah: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Toggle translation language between English and Roman Urdu
     */
    fun toggleTranslationLanguage() {
        val newLanguage = if (_uiState.value.translationLanguage == TranslationPreferenceRepository.LANGUAGE_ENGLISH) {
            TranslationPreferenceRepository.LANGUAGE_ROMAN_URDU
        } else {
            TranslationPreferenceRepository.LANGUAGE_ENGLISH
        }
        
        translationPreference.setTranslationLanguage(newLanguage)
        _uiState.value = _uiState.value.copy(translationLanguage = newLanguage)
    }
    
    /**
     * Clear selected surah and return to surah list
     */
    fun clearSelectedSurah() {
        _uiState.value = _uiState.value.copy(
            selectedSurah = null
        )
    }
    
    /**
     * Clear error message
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

