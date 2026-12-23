package com.example.myloveapp.ui.photos

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.PhotoMemory
import com.example.myloveapp.repository.PhotoRepository
import com.example.myloveapp.services.PhotoStorageService
import com.example.myloveapp.services.MemoryNotificationService
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * ViewModel for photo memories gallery
 */
class PhotoMemoriesViewModel(
    private val photoRepository: PhotoRepository,
    private val photoStorageService: PhotoStorageService,
    private val memoryNotificationService: MemoryNotificationService
) : ViewModel() {
    
    // UI State
    private val _uiState = MutableStateFlow(PhotoMemoriesUiState())
    val uiState: StateFlow<PhotoMemoriesUiState> = _uiState.asStateFlow()
    
    init {
        observePhotos()
        scheduleMemoryReminders()
    }
    
    /**
     * Observe all photo memories
     */
    private fun observePhotos() {
        viewModelScope.launch {
            photoRepository.getAllPhotos().collect { photos ->
                _uiState.value = _uiState.value.copy(photos = photos)
            }
        }
    }
    
    /**
     * Add a new photo memory
     */
    fun addPhoto(uri: Uri, caption: String, location: String? = null) {
        viewModelScope.launch {
            var savedFileName: String? = null
            try {
                savedFileName = photoStorageService.savePhotoFromUri(uri)
                if (savedFileName == null) {
                    _uiState.value = _uiState.value.copy(error = "Failed to save photo")
                    return@launch
                }

                val now = Calendar.getInstance().timeInMillis
                val photoMemory = PhotoMemory(
                    fileName = savedFileName,
                    caption = caption,
                    dateAdded = now,
                    dateTaken = now,
                    location = location
                )
                photoRepository.insertPhoto(photoMemory)

                _uiState.value = _uiState.value.copy(
                    successMessage = "Photo added successfully"
                )
            } catch (e: Exception) {
                // If inserting metadata fails, remove the copied file so it
                // does not become an invisible orphan in private storage.
                savedFileName?.let { photoStorageService.deletePhotoFile(it) }
                _uiState.value = _uiState.value.copy(
                    error = "Error adding photo: ${e.message}"
                )
            }
        }
    }

    /**
     * Update photo caption
     */
    fun updatePhotoCaption(photo: PhotoMemory, newCaption: String) {
        viewModelScope.launch {
            try {
                val updated = photo.copy(caption = newCaption)
                photoRepository.updatePhoto(updated)
                
                _uiState.value = _uiState.value.copy(
                    successMessage = "Caption updated"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error updating caption: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Delete photo memory
     */
    fun deletePhoto(photo: PhotoMemory) {
        viewModelScope.launch {
            try {
                // Delete file
                photoStorageService.deletePhotoFile(photo.fileName)
                
                // Delete database entry
                photoRepository.deletePhoto(photo)
                
                _uiState.value = _uiState.value.copy(
                    successMessage = "Photo deleted"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error deleting photo: ${e.message}"
                )
            }
        }
    }
    
    /**
     * Get photo bitmap
     */
    fun getPhotoBitmap(fileName: String): android.graphics.Bitmap? =
        photoStorageService.loadPhotoBitmap(fileName)

    /** Loads a smaller bitmap for the three-column gallery grid. */
    fun getPhotoThumbnailBitmap(fileName: String): android.graphics.Bitmap? =
        photoStorageService.loadPhotoBitmap(
            fileName,
            PhotoStorageService.THUMBNAIL_MAX_DIMENSION
        )
    
    /**
     * Schedule random memory reminder notifications
     */
    private fun scheduleMemoryReminders() {
        viewModelScope.launch {
            try {
                val photos = photoRepository.getAllPhotosList()
                if (photos.isNotEmpty()) {
                    memoryNotificationService.scheduleRandomMemoryReminders()
                }
            } catch (e: Exception) {
                android.util.Log.e("PhotoMemoriesViewModel", "Error scheduling reminders: ${e.message}")
            }
        }
    }
    
    /**
     * Clear error message
     */
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    /**
     * Clear success message
     */
    fun clearSuccessMessage() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }
}

/**
 * UI State for photo memories
 */
data class PhotoMemoriesUiState(
    val photos: List<PhotoMemory> = emptyList(),
    val error: String? = null,
    val successMessage: String? = null
)

