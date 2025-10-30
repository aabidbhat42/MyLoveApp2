package com.example.myloveapp.menstrual

import kotlinx.coroutines.flow.Flow

class MenstrualRepository(
    private val dao: MenstrualCycleDao
) {
    fun getAllCycles(): Flow<List<MenstrualCycle>> = dao.getAllCycles()
    suspend fun insertCycle(cycle: MenstrualCycle): Long = dao.insert(cycle)
    suspend fun deleteCycle(cycle: MenstrualCycle) = dao.delete(cycle)
}


