package com.example.myloveapp.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Service for managing photo storage securely in app's private folder
 * 
 * Features:
 * - Save photos to private storage
 * - Load photos from storage
 * - Delete photos
 * - Secure file management
 */
class PhotoStorageService(private val context: Context) {
    
    companion object {
        private const val TAG = "PhotoStorageService"
        private const val PHOTOS_DIR = "memories"
    }
    
    private val photosDir: File by lazy {
        File(context.filesDir, PHOTOS_DIR).also { dir ->
            if (!dir.exists()) {
                dir.mkdirs()
            }
        }
    }
    
    /**
     * Save photo from URI to private storage
     * 
     * @param uri Source URI of the photo
     * @return Filename of saved photo, or null if failed
     */
    suspend fun savePhotoFromUri(uri: Uri): String? {
        return try {
            val fileName = "${UUID.randomUUID()}.jpg"
            val file = File(photosDir, fileName)
            
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(file).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            
            Log.d(TAG, "Photo saved: $fileName")
            fileName
        } catch (e: Exception) {
            Log.e(TAG, "Error saving photo: ${e.message}", e)
            null
        }
    }
    
    /**
     * Load photo bitmap from storage
     * 
     * @param fileName Filename of the photo
     * @return Bitmap or null if not found
     */
    fun loadPhotoBitmap(fileName: String): Bitmap? {
        return try {
            val file = File(photosDir, fileName)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else {
                Log.w(TAG, "Photo file not found: $fileName")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error loading photo: ${e.message}", e)
            null
        }
    }
    
    /**
     * Get photo file path
     */
    fun getPhotoPath(fileName: String): String? {
        val file = File(photosDir, fileName)
        return if (file.exists()) file.absolutePath else null
    }
    
    /**
     * Get photo URI
     */
    fun getPhotoUri(fileName: String): Uri? {
        val file = File(photosDir, fileName)
        return if (file.exists()) {
            Uri.fromFile(file)
        } else {
            null
        }
    }
    
    /**
     * Delete photo file
     */
    fun deletePhotoFile(fileName: String): Boolean {
        return try {
            val file = File(photosDir, fileName)
            if (file.exists()) {
                val deleted = file.delete()
                Log.d(TAG, "Photo deleted: $fileName - $deleted")
                deleted
            } else {
                Log.w(TAG, "Photo file not found for deletion: $fileName")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting photo: ${e.message}", e)
            false
        }
    }
    
    /**
     * Get storage directory size
     */
    fun getStorageSize(): Long {
        return try {
            var size = 0L
            photosDir.listFiles()?.forEach { file ->
                size += file.length()
            }
            size
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating storage size: ${e.message}", e)
            0L
        }
    }
    
    /**
     * Delete all photos (for privacy/reset)
     */
    fun deleteAllPhotos(): Boolean {
        return try {
            photosDir.listFiles()?.forEach { file ->
                file.delete()
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting all photos: ${e.message}", e)
            false
        }
    }
}

