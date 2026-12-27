package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.services.CycleTrackerService
import com.example.myloveapp.services.findOverlappingPeriod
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
    @Transaction
    suspend fun findOverlappingCycle(
        startDate: Long,
        endDate: Long?,
        excludeCycleId: Long = 0
    ): Cycle? = CycleTrackerService().findOverlappingPeriod(
        getAllCyclesList(),
        startDate,
        endDate,
        excludeCycleId
    )
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCycle(cycle: Cycle): Long

    @Insert(onConflict = OnConflictStrategy.ABORT)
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
    /** Keep history intact when a period with linked mood or symptom entries is removed. */
    @Query("""
        DELETE FROM cycles
        WHERE id = :cycleId
          AND NOT EXISTS (SELECT 1 FROM moods WHERE cycleId = :cycleId)
          AND NOT EXISTS (SELECT 1 FROM symptoms WHERE cycleId = :cycleId)
    """)
    suspend fun deleteCycle(cycleId: Long): Int
    @Transaction
    suspend fun deletePeriodAndEntries(cycleId: Long) {
        deleteMoodsForCycle(cycleId)
        deleteSymptomsForCycle(cycleId)
        deleteCycle(cycleId)
    }

    @Query("DELETE FROM moods WHERE cycleId = :cycleId")
    suspend fun deleteMoodsForCycle(cycleId: Long)

    @Query("DELETE FROM symptoms WHERE cycleId = :cycleId")
    suspend fun deleteSymptomsForCycle(cycleId: Long)

    @Query("DELETE FROM cycles")
    suspend fun deleteAllCycles()
}
