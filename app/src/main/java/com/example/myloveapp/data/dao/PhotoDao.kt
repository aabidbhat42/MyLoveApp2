package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.PhotoMemory
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for PhotoMemory entity
 */
@Dao
interface PhotoDao {
    
    /**
     * Get all photo memories ordered by date added (newest first)
     */
    @Query("SELECT * FROM photo_memories ORDER BY dateAdded DESC")
    fun getAllPhotos(): Flow<List<PhotoMemory>>
    
    /**
     * Get all photo memories as list (for notifications)
     */
    @Query("SELECT * FROM photo_memories ORDER BY dateAdded DESC")
    suspend fun getAllPhotosList(): List<PhotoMemory>
    
    /**
     * Get photo memory by ID
     */
    @Query("SELECT * FROM photo_memories WHERE id = :id LIMIT 1")
    suspend fun getPhotoById(id: Long): PhotoMemory?
    
    /**
     * Get random photo memory (for notifications)
     */
    @Query("SELECT * FROM photo_memories ORDER BY RANDOM() LIMIT 1")
    suspend fun getRandomPhoto(): PhotoMemory?
    
    /**
     * Get photos by date range
     */
    @Query("SELECT * FROM photo_memories WHERE dateTaken >= :startDate AND dateTaken <= :endDate ORDER BY dateTaken DESC")
    suspend fun getPhotosByDateRange(startDate: Long, endDate: Long): List<PhotoMemory>
    
    /**
     * Insert a new photo memory
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhoto(photo: PhotoMemory): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllPhotos(photos: List<PhotoMemory>)
    
    /**
     * Update an existing photo memory
     */
    @Update
    suspend fun updatePhoto(photo: PhotoMemory)
    
    /**
     * Delete a photo memory
     */
    @Delete
    suspend fun deletePhoto(photo: PhotoMemory)
    
    /**
     * Delete all photo memories (for privacy)
     */
    @Query("DELETE FROM photo_memories")
    suspend fun deleteAllPhotos()
}

