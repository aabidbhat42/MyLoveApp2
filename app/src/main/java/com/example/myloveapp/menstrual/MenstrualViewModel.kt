package com.example.myloveapp.menstrual

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MenstrualViewModel(
    application: Application
) : AndroidViewModel(application) {
    private val repository: MenstrualRepository
    val cycles: StateFlow<List<MenstrualCycle>>

    init {
        val db = MenstrualDatabase.getDatabase(application.applicationContext)
        val dao = db.menstrualCycleDao()
        repository = MenstrualRepository(dao)
        cycles = repository.getAllCycles().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    }

    fun insertCycle(cycle: MenstrualCycle) = viewModelScope.launch {
        repository.insertCycle(cycle)
    }
    fun deleteCycle(cycle: MenstrualCycle) = viewModelScope.launch {
        repository.deleteCycle(cycle)
    }
}


