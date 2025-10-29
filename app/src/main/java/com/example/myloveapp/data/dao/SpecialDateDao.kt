package com.example.myloveapp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.myloveapp.data.models.SpecialDate
import kotlinx.coroutines.flow.Flow

@Dao
interface SpecialDateDao {
    
    @Query("SELECT * FROM special_dates WHERE enabled = 1 ORDER BY month, day")
    fun getAllEnabledDates(): Flow<List<SpecialDate>>
    
    @Query("SELECT * FROM special_dates ORDER BY month, day")
    fun getAllDates(): Flow<List<SpecialDate>>
    
    @Query("SELECT * FROM special_dates WHERE month = :month AND day = :day AND enabled = 1 LIMIT 1")
    suspend fun getDateByMonthAndDay(month: Int, day: Int): SpecialDate?
    
    @Query("SELECT * FROM special_dates WHERE id = :id")
    suspend fun getDateById(id: Long): SpecialDate?
    
    @Insert
    suspend fun insert(date: SpecialDate): Long
    
    @Insert
    suspend fun insertAll(dates: List<SpecialDate>)
    
    @Update
    suspend fun update(date: SpecialDate)
    
    @Query("DELETE FROM special_dates WHERE id = :id")
    suspend fun delete(id: Long)
}

