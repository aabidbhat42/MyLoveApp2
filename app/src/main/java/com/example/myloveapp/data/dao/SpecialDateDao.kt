package com.example.myloveapp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.OnConflictStrategy
import androidx.room.Update
import com.example.myloveapp.data.models.SpecialDate
import kotlinx.coroutines.flow.Flow

@Dao
interface SpecialDateDao {
    
    @Query("SELECT * FROM special_dates WHERE enabled = 1 ORDER BY month, day")
    fun getAllEnabledDates(): Flow<List<SpecialDate>>
    
    @Query("SELECT * FROM special_dates ORDER BY month, day")
    fun getAllDates(): Flow<List<SpecialDate>>

    @Query("SELECT * FROM special_dates ORDER BY month, day")
    suspend fun getAllDatesList(): List<SpecialDate>
    
    @Query("SELECT * FROM special_dates WHERE month = :month AND day = :day AND enabled = 1 LIMIT 1")
    suspend fun getDateByMonthAndDay(month: Int, day: Int): SpecialDate?
    
    @Query("SELECT * FROM special_dates WHERE id = :id")
    suspend fun getDateById(id: Long): SpecialDate?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(date: SpecialDate): Long
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(dates: List<SpecialDate>)

    @Query("DELETE FROM special_dates")
    suspend fun deleteAll()
    
    @Update
    suspend fun update(date: SpecialDate)
    
    @Query("DELETE FROM special_dates WHERE id = :id")
    suspend fun delete(id: Long)
}

