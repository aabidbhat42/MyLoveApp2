package com.example.myloveapp.repository

import com.example.myloveapp.data.dao.SleepDao
import com.example.myloveapp.data.models.SleepEntry
import kotlinx.coroutines.flow.Flow

/**
 * Repository for sleep data
 */
class SleepRepository(private val sleepDao: SleepDao) {
    
    fun getAllSleepEntries(): Flow<List<SleepEntry>> = sleepDao.getAllSleepEntries()
    
    suspend fun getAllSleepEntriesList(): List<SleepEntry> = sleepDao.getAllSleepEntriesList()
    
    suspend fun getSleepEntryForDate(date: Long): SleepEntry? = sleepDao.getSleepEntryForDate(date)
    
    suspend fun getRecentSleepEntries(limit: Int = 30): List<SleepEntry> = sleepDao.getRecentSleepEntries(limit)
    
    suspend fun insertSleepEntry(sleepEntry: SleepEntry): Long = sleepDao.insertSleepEntry(sleepEntry)
    
    suspend fun updateSleepEntry(sleepEntry: SleepEntry) = sleepDao.updateSleepEntry(sleepEntry)
    
    suspend fun deleteSleepEntry(sleepEntry: SleepEntry) = sleepDao.deleteSleepEntry(sleepEntry)
    
    suspend fun deleteAllSleepEntries() = sleepDao.deleteAllSleepEntries()
}

