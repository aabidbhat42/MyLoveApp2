package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.Cycle
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Cycle entity
 * Provides database operations for cycle data
 */
@Dao
interface CycleDao {
    
    /**
     * Get all cycles ordered by start date (newest first)
     */
    @Query("SELECT * FROM cycles ORDER BY startDate DESC")
    fun getAllCycles(): Flow<List<Cycle>>
    
    /**
     * Get all cycles as list (for ML training)
     */
    @Query("SELECT * FROM cycles ORDER BY startDate DESC")
    suspend fun getAllCyclesList(): List<Cycle>
    
    /**
     * Get the most recent cycle
     */
    @Query("SELECT * FROM cycles ORDER BY startDate DESC LIMIT 1")
    suspend fun getCurrentCycle(): Cycle?
    
    /**
     * Get cycle by ID
     */
    @Query("SELECT * FROM cycles WHERE id = :cycleId")
    suspend fun getCycleById(cycleId: Long): Cycle?
    
    /**
     * Get cycles within date range
     */
    @Query("SELECT * FROM cycles WHERE startDate >= :startDate AND startDate <= :endDate ORDER BY startDate DESC")
    suspend fun getCyclesInRange(startDate: Long, endDate: Long): List<Cycle>
    
    /**
     * Insert a new cycle
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCycle(cycle: Cycle): Long
    
    /**
     * Update an existing cycle
     */
    @Update
    suspend fun updateCycle(cycle: Cycle)
    
    /**
     * Delete a cycle
     */
    @Delete
    suspend fun deleteCycle(cycle: Cycle)
    
    /**
     * Delete all cycles (for privacy/backup)
     */
    @Query("DELETE FROM cycles")
    suspend fun deleteAllCycles()
    
    /**
     * Calculate average cycle length from all cycles
     */
    @Query("""
        SELECT AVG(CASE 
            WHEN endDate IS NOT NULL THEN (julianday(endDate / 1000.0, 'unixepoch') - julianday(startDate / 1000.0, 'unixepoch'))
            ELSE (julianday('now') - julianday(startDate / 1000.0, 'unixepoch'))
        END) as avgLength
        FROM cycles 
        WHERE startDate IS NOT NULL
    """)
    suspend fun getAverageCycleLength(): Double?
}

