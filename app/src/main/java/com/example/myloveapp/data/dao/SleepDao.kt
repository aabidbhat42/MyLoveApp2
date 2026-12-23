package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.SleepEntry
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for SleepEntry entity
 */
@Dao
interface SleepDao {
    
    /**
     * Get all sleep entries ordered by date (newest first)
     */
    @Query("SELECT * FROM sleep_entries ORDER BY date DESC")
    fun getAllSleepEntries(): Flow<List<SleepEntry>>
    
    /**
     * Get all sleep entries as list (for habit learning)
     */
    @Query("SELECT * FROM sleep_entries ORDER BY date DESC")
    suspend fun getAllSleepEntriesList(): List<SleepEntry>
    
    @Query("SELECT * FROM sleep_entries ORDER BY date DESC")
    suspend fun getAllSleepEntriesList(): List<SleepEntry>

    /**
     * Get sleep entry for a specific date
     */
    @Query("SELECT * FROM sleep_entries WHERE date = :date LIMIT 1")
    suspend fun getSleepEntryForDate(date: Long): SleepEntry?
    
    /**
     * Get recent sleep entries (last N days)
     */
    @Query("SELECT * FROM sleep_entries ORDER BY date DESC LIMIT :limit")
    suspend fun getRecentSleepEntries(limit: Int = 30): List<SleepEntry>
    
    /**
     * Insert a new sleep entry
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepEntry(sleepEntry: SleepEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSleepEntries(entries: List<SleepEntry>)
    
    /**
     * Update an existing sleep entry
     */
    @Update
    suspend fun updateSleepEntry(sleepEntry: SleepEntry)
    
    /**
     * Delete a sleep entry
     */
    @Delete
    suspend fun deleteSleepEntry(sleepEntry: SleepEntry)
    
    /**
     * Delete all sleep entries (for privacy)
     */
    @Query("DELETE FROM sleep_entries")
    suspend fun deleteAllSleepEntries()
}

