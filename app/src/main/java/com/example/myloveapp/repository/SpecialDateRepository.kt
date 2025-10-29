package com.example.myloveapp.repository

import com.example.myloveapp.data.dao.SpecialDateDao
import com.example.myloveapp.data.models.SpecialDate
import kotlinx.coroutines.flow.Flow

/**
 * Repository for managing special dates
 */
class SpecialDateRepository(private val specialDateDao: SpecialDateDao) {
    
    /**
     * Get all enabled special dates
     */
    fun getAllEnabledDates(): Flow<List<SpecialDate>> {
        return specialDateDao.getAllEnabledDates()
    }
    
    /**
     * Get all special dates (enabled and disabled)
     */
    fun getAllDates(): Flow<List<SpecialDate>> {
        return specialDateDao.getAllDates()
    }
    
    /**
     * Get special date by month and day
     */
    suspend fun getDateByMonthAndDay(month: Int, day: Int): SpecialDate? {
        return specialDateDao.getDateByMonthAndDay(month, day)
    }
    
    /**
     * Get special date by ID
     */
    suspend fun getDateById(id: Long): SpecialDate? {
        return specialDateDao.getDateById(id)
    }
    
    /**
     * Get today's special date if it exists
     */
    suspend fun getTodaySpecialDate(): SpecialDate? {
        val calendar = java.util.Calendar.getInstance()
        val month = calendar.get(java.util.Calendar.MONTH) + 1 // Calendar.MONTH is 0-based
        val day = calendar.get(java.util.Calendar.DAY_OF_MONTH)
        return specialDateDao.getDateByMonthAndDay(month, day)
    }
    
    /**
     * Insert a new special date
     */
    suspend fun insert(date: SpecialDate): Long {
        return specialDateDao.insert(date)
    }
    
    /**
     * Insert multiple special dates
     */
    suspend fun insertAll(dates: List<SpecialDate>) {
        specialDateDao.insertAll(dates)
    }
    
    /**
     * Update a special date
     */
    suspend fun update(date: SpecialDate) {
        specialDateDao.update(date)
    }
    
    /**
     * Delete a special date
     */
    suspend fun delete(id: Long) {
        specialDateDao.delete(id)
    }
}

