package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.Cycle
import kotlinx.coroutines.flow.Flow

@Dao
interface CycleDao {
    @Query("SELECT * FROM cycles ORDER BY startDate DESC")
    fun getAllCycles(): Flow<List<Cycle>>
    @Query("SELECT * FROM cycles ORDER BY startDate DESC")
    suspend fun getAllCyclesList(): List<Cycle>
    @Query("SELECT * FROM cycles ORDER BY startDate DESC LIMIT 1")
    suspend fun getCurrentCycle(): Cycle?
    @Query("SELECT * FROM cycles WHERE id = :cycleId")
    suspend fun getCycleById(cycleId: Long): Cycle?
    @Query("SELECT * FROM cycles WHERE startDate >= :startDate AND startDate <= :endDate ORDER BY startDate DESC")
    suspend fun getCyclesInRange(startDate: Long, endDate: Long): List<Cycle>
    @Query("""
        SELECT * FROM cycles
        WHERE id != :excludeCycleId
          AND startDate <= COALESCE(:endDate, 9223372036854775807)
          AND COALESCE(endDate, 9223372036854775807) >= :startDate
        ORDER BY startDate DESC
        LIMIT 1
    """)
    suspend fun findOverlappingCycle(
        startDate: Long,
        endDate: Long?,
        excludeCycleId: Long = 0
    ): Cycle?
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCycle(cycle: Cycle): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllCycles(cycles: List<Cycle>)

    @Transaction
    suspend fun insertCycleIfNoOverlap(cycle: Cycle): Long {
        if (findOverlappingCycle(cycle.startDate, cycle.endDate) != null) return -1L
        return insertCycle(cycle)
    }
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertImportedCycle(cycle: Cycle): Long
    @Query("SELECT COUNT(*) FROM cycles WHERE legacyMenstrualId IS NOT NULL")
    suspend fun countImportedLegacyCycles(): Int
    @Update
    suspend fun updateCycle(cycle: Cycle)
    @Delete
    suspend fun deleteCycle(cycle: Cycle)
    @Query("DELETE FROM cycles")
    suspend fun deleteAllCycles()
    @Query("""
        SELECT AVG(CASE
            WHEN endDate IS NOT NULL THEN (julianday(endDate / 1000.0, 'unixepoch') - julianday(startDate / 1000.0, 'unixepoch'))
            ELSE (julianday('now') - julianday(startDate / 1000.0, 'unixepoch'))
        END) as avgLength
        FROM cycles WHERE startDate IS NOT NULL
    """)
    suspend fun getAverageCycleLength(): Double?
}
