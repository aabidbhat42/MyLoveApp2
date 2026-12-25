package com.example.myloveapp.repository

import com.example.myloveapp.data.dao.CycleDao
import com.example.myloveapp.data.dao.MoodDao
import com.example.myloveapp.data.dao.SymptomDao
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.Symptom
import kotlinx.coroutines.flow.Flow

/**
 * Repository for cycle tracking data
 * Provides clean interface between ViewModel and database
 */
class CycleRepository(
    private val cycleDao: CycleDao,
    private val moodDao: MoodDao,
    private val symptomDao: SymptomDao
) {
    
    // Cycle operations
    fun getAllCycles(): Flow<List<Cycle>> = cycleDao.getAllCycles()
    
    suspend fun getAllCyclesList(): List<Cycle> = cycleDao.getAllCyclesList()
    
    suspend fun getCurrentCycle(): Cycle? = cycleDao.getCurrentCycle()
    
    suspend fun getCycleById(cycleId: Long): Cycle? = cycleDao.getCycleById(cycleId)

    suspend fun findOverlappingCycle(
        startDate: Long,
        endDate: Long?,
        excludeCycleId: Long = 0
    ): Cycle? = cycleDao.findOverlappingCycle(startDate, endDate, excludeCycleId)
    
    suspend fun insertCycle(cycle: Cycle): Long = cycleDao.insertCycle(cycle)

    suspend fun insertCycleIfNoOverlap(cycle: Cycle): Long =
        cycleDao.insertCycleIfNoOverlap(cycle)
    
    suspend fun updateCycle(cycle: Cycle) = cycleDao.updateCycle(cycle)
    
    suspend fun deleteCycle(cycle: Cycle): Boolean = cycleDao.deleteCycle(cycle.id) > 0

    suspend fun deletePeriodRecord(cycleId: Long) {
        moodDao.deleteMoodsForCycle(cycleId)
        symptomDao.deleteSymptomsForCycle(cycleId)
        cycleDao.deleteCycle(cycleId)
    }
    
    
    // Mood operations
    fun getMoodsForCycle(cycleId: Long): Flow<List<Mood>> = moodDao.getMoodsForCycle(cycleId)
    fun getAllMoods(): Flow<List<Mood>> = moodDao.getAllMoods()
    
    suspend fun getMoodsForCycleList(cycleId: Long): List<Mood> = moodDao.getMoodsForCycleList(cycleId)
    
    suspend fun getAllMoodsForTraining(): List<Mood> = moodDao.getAllMoodsForTraining()
    
    suspend fun getMoodOnDate(dateStart: Long, dateEnd: Long): Mood? = moodDao.getMoodOnDate(dateStart, dateEnd)
    
    suspend fun insertMood(mood: Mood): Long = moodDao.insertMood(mood)
    
    suspend fun updateMood(mood: Mood) = moodDao.updateMood(mood)
    
    suspend fun deleteMood(mood: Mood) = moodDao.deleteMood(mood)
    
    suspend fun getRecentMoods(limit: Int = 100): List<Mood> = moodDao.getRecentMoods(limit)
    
    // Symptom operations
    fun getSymptomsForCycle(cycleId: Long): Flow<List<Symptom>> = symptomDao.getSymptomsForCycle(cycleId)
    fun getAllSymptoms(): Flow<List<Symptom>> = symptomDao.getAllSymptoms()
    
    suspend fun getSymptomsForCycleList(cycleId: Long): List<Symptom> = symptomDao.getSymptomsForCycleList(cycleId)
    
    suspend fun getSymptomsOnDate(dateStart: Long, dateEnd: Long): List<Symptom> = symptomDao.getSymptomsOnDate(dateStart, dateEnd)
    
    suspend fun insertSymptom(symptom: Symptom): Long = symptomDao.insertSymptom(symptom)
    
    suspend fun updateSymptom(symptom: Symptom) = symptomDao.updateSymptom(symptom)
    
    suspend fun deleteSymptom(symptom: Symptom) = symptomDao.deleteSymptom(symptom)
    
    /**
     * Delete all data (for privacy/backup)
     */
    suspend fun deleteAllData() {
        moodDao.deleteAllMoods()
        symptomDao.deleteAllSymptoms()
        cycleDao.deleteAllCycles()
    }
}

