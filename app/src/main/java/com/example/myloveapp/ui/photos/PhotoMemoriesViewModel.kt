package com.example.myloveapp.ui.photos

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myloveapp.data.models.PhotoMemory
import com.example.myloveapp.repository.PhotoRepository
import com.example.myloveapp.services.PhotoStorageService
import com.example.myloveapp.services.MemoryNotificationService
import kotlinx.coroutines.Dispatchers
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

    private val _uiState = MutableStateFlow(PhotoMemoriesUiState())
    val uiState: StateFlow<PhotoMemoriesUiState> = _uiState.asStateFlow()

    init {
        observePhotos()
        scheduleMemoryReminders()
    }

    private fun observePhotos() {
        viewModelScope.launch {
            photoRepository.getAllPhotos().collect { photos ->
                _uiState.value = _uiState.value.copy(photos = photos)
            }
        }
    }

    /** Copies and validates the selected image away from the main thread. */
    fun addPhoto(uri: Uri, caption: String, location: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            var savedFileName: String? = null
            try {
                savedFileName = photoStorageService.savePhotoFromUri(uri)
                if (savedFileName == null) {
                    _uiState.value = _uiState.value.copy(
                        error = "Could not import this image. Choose a valid image smaller than 100 MB."
                    )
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
                    error = "Error adding photo: ${e.message ?: "unknown error"}"
                )
            }
        }
    }

    fun updatePhotoCaption(photo: PhotoMemory, newCaption: String) {
        viewModelScope.launch {
            try {
                photoRepository.updatePhoto(photo.copy(caption = newCaption))
                _uiState.value = _uiState.value.copy(successMessage = "Caption updated")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error updating caption: ${e.message ?: "unknown error"}"
                )
            }
        }
    }

    fun deletePhoto(photo: PhotoMemory) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Preserve the database row if the file cannot be deleted.
                if (!photoStorageService.deletePhotoFile(photo.fileName)) {
                    throw IllegalStateException("Could not delete the photo file")
                }
                photoRepository.deletePhoto(photo)
                _uiState.value = _uiState.value.copy(successMessage = "Photo deleted")
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    error = "Error deleting photo: ${e.message ?: "unknown error"}"
                )
            }
        }
    }

    fun getPhotoBitmap(fileName: String): android.graphics.Bitmap? =
        photoStorageService.loadPhotoBitmap(fileName)

    /** Loads a smaller bitmap for the three-column gallery grid. */
    fun getPhotoThumbnailBitmap(fileName: String): android.graphics.Bitmap? =
        photoStorageService.loadPhotoBitmap(
            fileName,
            PhotoStorageService.THUMBNAIL_MAX_DIMENSION
        )

    private fun scheduleMemoryReminders() {
        viewModelScope.launch {
            try {
                val photos = photoRepository.getAllPhotosList()
                if (photos.isNotEmpty()) {
                    memoryNotificationService.scheduleRandomMemoryReminders()
                }
            } catch (e: Exception) {
                android.util.Log.e(
                    "PhotoMemoriesViewModel",
                    "Error scheduling reminders: ${e.message}"
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun clearSuccessMessage() {
        _uiState.value = _uiState.value.copy(successMessage = null)
    }
}

data class PhotoMemoriesUiState(
    val photos: List<PhotoMemory> = emptyList(),
    val error: String? = null,
    val successMessage: String? = null
)
