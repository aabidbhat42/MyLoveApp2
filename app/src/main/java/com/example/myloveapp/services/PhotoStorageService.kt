package com.example.myloveapp.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

/**
 * Stores memory photos in app-private storage and decodes bounded, cached
 * bitmaps so a gallery grid does not load full-resolution images.
 */
class PhotoStorageService(private val context: Context) {

    companion object {
        private const val TAG = "PhotoStorageService"
        private const val PHOTOS_DIR = "memories"
        const val THUMBNAIL_MAX_DIMENSION = 512
        private const val DETAIL_MAX_DIMENSION = 2048
        const val MAX_IMPORT_BYTES = 100L * 1024L * 1024L
        private const val MAX_SOURCE_DIMENSION = 30_000

        // Keep bitmap memory bounded to approximately one eighth of the app heap.
        private val bitmapCache = object : LruCache<String, Bitmap>(
            (Runtime.getRuntime().maxMemory() / 1024L / 8L)
                .coerceAtLeast(1024L)
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        ) {
            override fun sizeOf(key: String, bitmap: Bitmap): Int =
                (bitmap.allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    private val photosDir: File by lazy {
        File(context.filesDir, PHOTOS_DIR).also { dir ->
            if (!dir.exists() && !dir.mkdirs()) {
                Log.w(TAG, "Could not create private photo directory")
            }
        }
    }

    /**
     * Streams an image into a temporary private file with a hard byte limit.
     * The file is promoted only after the image header has been validated.
     */
    suspend fun savePhotoFromUri(uri: Uri): String? {
        var temporaryFile: File? = null
        var destinationFile: File? = null
        return try {
            if (!photosDir.exists() && !photosDir.mkdirs()) return null

            val fileName = "${UUID.randomUUID()}.jpg"
            val outputFile = File(photosDir, fileName)
            val tempFile = File(photosDir, ".$fileName.part")
            temporaryFile = tempFile
            destinationFile = outputFile

            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { source ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var totalBytes = 0L
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        totalBytes += count
                        require(totalBytes <= MAX_IMPORT_BYTES) {
                            "Selected image exceeds the 100 MB import limit"
                        }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            }

            require(tempFile.isFile && tempFile.length() > 0L) {
                "Selected image is empty"
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, bounds)
            require(
                bounds.outWidth > 0 && bounds.outHeight > 0 &&
                    bounds.outWidth <= MAX_SOURCE_DIMENSION &&
                    bounds.outHeight <= MAX_SOURCE_DIMENSION
            ) { "Selected file is not a supported image or has invalid dimensions" }

            require(tempFile.renameTo(outputFile)) {
                "Could not finish saving the selected image"
            }
            temporaryFile = null
            fileName
        } catch (e: Exception) {
            temporaryFile?.delete()
            destinationFile?.takeIf { it.exists() }?.delete()
            Log.e(TAG, "Error saving selected photo", e)
            null
        }
    }

    /**
     * Loads a downsampled image. Thumbnails should use 512 px and the detail
     * view uses 2048 px; decoding always happens on the caller's chosen thread.
     */
    fun loadPhotoBitmap(
        fileName: String,
        maxDimension: Int = DETAIL_MAX_DIMENSION
    ): Bitmap? {
        val boundedDimension = maxDimension.coerceIn(128, 4096)
        val file = resolvePhotoFile(fileName) ?: return null
        if (!file.isFile) return null

        val cacheKey = "$fileName:$boundedDimension"
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
            bitmapCache.remove(cacheKey)
        }

        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val options = BitmapFactory.Options().apply {
                inSampleSize = calculatePhotoInSampleSize(
                    bounds.outWidth,
                    bounds.outHeight,
                    boundedDimension
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = BitmapFactory.decodeFile(file.absolutePath, options)
            if (bitmap != null) bitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (e: Exception) {
            Log.w(TAG, "Unable to decode stored memory photo", e)
            null
        }
    }

    fun getPhotoPath(fileName: String): String? =
        resolvePhotoFile(fileName)?.takeIf { it.isFile }?.absolutePath

    fun getPhotoUri(fileName: String): Uri? =
        resolvePhotoFile(fileName)?.takeIf { it.isFile }?.let(Uri::fromFile)

    fun deletePhotoFile(fileName: String): Boolean {
        val file = resolvePhotoFile(fileName) ?: return false
        return try {
            val deleted = !file.exists() || file.delete()
            if (deleted) removeCachedBitmaps(fileName)
            deleted
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting memory photo", e)
            false
        }
    }

    fun getStorageSize(): Long = try {
        photosDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
    } catch (e: Exception) {
        Log.e(TAG, "Error calculating photo storage size", e)
        0L
    }

    fun deleteAllPhotos(): Boolean {
        return try {
            val files = photosDir.listFiles()?.filter { it.isFile } ?: emptyList()
            var allDeleted = true
            files.forEach { file ->
                if (!file.delete()) allDeleted = false
                else removeCachedBitmaps(file.name)
            }
            allDeleted
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting all memory photos", e)
            false
        }
    }

    private fun resolvePhotoFile(fileName: String): File? {
        if (
            fileName.isBlank() ||
            fileName == "." ||
            fileName == ".." ||
            fileName.contains('/') ||
            fileName.contains('\\')
        ) return null
        return File(photosDir, fileName)
    }

    /** Clears cached decoded images after a restore replaces the photo directory. */
    fun clearBitmapCache() {
        bitmapCache.evictAll()
    }

    private fun removeCachedBitmaps(fileName: String) {
        val prefix = "$fileName:"
        bitmapCache.snapshot().keys
            .filter { it.startsWith(prefix) }
            .forEach(bitmapCache::remove)
    }
}

/**
 * Uses the longest source edge to select a power-of-two sample size, keeping
 * decoded bitmaps close to the requested maximum dimension.
 */
internal fun calculatePhotoInSampleSize(
    sourceWidth: Int,
    sourceHeight: Int,
    maxDimension: Int
): Int {
    if (sourceWidth <= 0 || sourceHeight <= 0 || maxDimension <= 0) return 1

    var sampleSize = 1
    while (
        sampleSize < (1 shl 30) &&
        max(sourceWidth / sampleSize, sourceHeight / sampleSize) > maxDimension
    ) {
        sampleSize *= 2
    }
    return sampleSize
}
