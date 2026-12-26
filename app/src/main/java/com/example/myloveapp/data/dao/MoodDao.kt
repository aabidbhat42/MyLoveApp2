package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Mood entity
 */
@Dao
interface MoodDao {
    
    /**
     * Get all moods for a specific cycle
     */
    @Query("SELECT * FROM moods WHERE cycleId = :cycleId ORDER BY date DESC")
    fun getMoodsForCycle(cycleId: Long): Flow<List<Mood>>

    /** Observe mood history across all cycles. */
    @Query("SELECT * FROM moods ORDER BY date DESC")
    fun getAllMoods(): Flow<List<Mood>>
    
    /**
     * Get all moods for a specific cycle as list (for ML training)
     */
    @Query("SELECT * FROM moods WHERE cycleId = :cycleId ORDER BY date DESC")
    suspend fun getMoodsForCycleList(cycleId: Long): List<Mood>
    
    /**
     * Get all moods for ML training (across all cycles)
     */
    @Query("SELECT * FROM moods ORDER BY date DESC")
    suspend fun getAllMoodsForTraining(): List<Mood>
    
    /**
     * Get mood on a specific date
     */
    @Query("SELECT * FROM moods WHERE date >= :dateStart AND date < :dateEnd LIMIT 1")
    suspend fun getMoodOnDate(dateStart: Long, dateEnd: Long): Mood?
    
    /**
     * Get moods by type for analysis
     */
    @Query("SELECT * FROM moods WHERE moodType = :type AND cycleId = :cycleId")
    suspend fun getMoodsByType(cycleId: Long, type: MoodType): List<Mood>
    
    /**
     * Get recent moods (last N entries) for ML training
     */
    @Query("SELECT * FROM moods ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentMoods(limit: Int = 100): List<Mood>
    
    /**
     * Insert a new mood
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMood(mood: Mood): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMoods(moods: List<Mood>)
    
    /**
     * Update an existing mood
     */
    @Update
    suspend fun updateMood(mood: Mood)
    
    /**
     * Delete a mood
     */
    @Delete
    suspend fun deleteMood(mood: Mood): Int
    
    /**
     * Delete all moods (for privacy)
     */
    @Query("DELETE FROM moods")
    suspend fun deleteAllMoods()

    @Query("DELETE FROM moods WHERE cycleId = :cycleId")
    suspend fun deleteMoodsForCycle(cycleId: Long)
}

