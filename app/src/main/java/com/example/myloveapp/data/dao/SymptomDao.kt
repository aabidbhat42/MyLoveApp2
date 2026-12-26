package com.example.myloveapp.data.dao

import androidx.room.*
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for Symptom entity
 */
@Dao
interface SymptomDao {
    
    /**
     * Get all symptoms for a specific cycle
     */
    @Query("SELECT * FROM symptoms WHERE cycleId = :cycleId ORDER BY date DESC")
    fun getSymptomsForCycle(cycleId: Long): Flow<List<Symptom>>

    /** Observe symptom history across all cycles. */
    @Query("SELECT * FROM symptoms ORDER BY date DESC")
    fun getAllSymptoms(): Flow<List<Symptom>>
    
    /**
     * Get all symptoms for a specific cycle as list (for ML training)
     */
    @Query("SELECT * FROM symptoms WHERE cycleId = :cycleId ORDER BY date DESC")
    suspend fun getSymptomsForCycleList(cycleId: Long): List<Symptom>
    
    /**
     * Get symptoms on a specific date
     */
    @Query("SELECT * FROM symptoms WHERE date >= :dateStart AND date < :dateEnd")
    suspend fun getSymptomsOnDate(dateStart: Long, dateEnd: Long): List<Symptom>
    
    /**
     * Get symptoms by type for ML analysis
     */
    @Query("SELECT * FROM symptoms WHERE symptomType = :type AND cycleId = :cycleId")
    suspend fun getSymptomsByType(cycleId: Long, type: SymptomType): List<Symptom>
    
    @Query("SELECT * FROM symptoms ORDER BY date DESC")
    suspend fun getAllSymptomsForBackup(): List<Symptom>

    /**
     * Insert a new symptom
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSymptom(symptom: Symptom): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSymptoms(symptoms: List<Symptom>)
    
    /**
     * Update an existing symptom
     */
    @Update
    suspend fun updateSymptom(symptom: Symptom)
    
    /**
     * Delete a symptom
     */
    @Delete
    suspend fun deleteSymptom(symptom: Symptom): Int
    
    /**
     * Delete all symptoms (for privacy)
     */
    @Query("DELETE FROM symptoms")
    suspend fun deleteAllSymptoms()

    @Query("DELETE FROM symptoms WHERE cycleId = :cycleId")
    suspend fun deleteSymptomsForCycle(cycleId: Long)
}

