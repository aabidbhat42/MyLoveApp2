package com.example.myloveapp.menstrual

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MenstrualCycleDao {
    @Query("SELECT * FROM menstrual_cycles ORDER BY id DESC")
    fun getAllCycles(): Flow<List<MenstrualCycle>>

    @Query("SELECT * FROM menstrual_cycles ORDER BY id ASC")
    suspend fun getAllCyclesList(): List<MenstrualCycle>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(cycle: MenstrualCycle): Long

    @Delete
    suspend fun delete(cycle: MenstrualCycle)
}
