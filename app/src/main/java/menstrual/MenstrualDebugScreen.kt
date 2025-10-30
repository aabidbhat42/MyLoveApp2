package com.example.myloveapp.menstrual

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate

@Composable
fun MenstrualDebugScreen(viewModel: MenstrualViewModel = viewModel()) {
    val cycles by viewModel.cycles.collectAsState(initial = emptyList())
    Column(modifier = Modifier.padding(all = 16.dp)) {
        Text(
            text = "Menstrual Cycle Debug Screen",
            style = MaterialTheme.typography.titleLarge
        )
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = {
            val testCycle = MenstrualCycle(
                startDateIso = LocalDate.now().toString(),
                endDateIso = null,
                flowLevel = 2,
                symptomsJson = null,
                mood = "Test Mood",
                notes = "Demo entry for debugging"
            )
            viewModel.insertCycle(testCycle)
        }, modifier = Modifier.fillMaxWidth()) {
            Text("Add Test Cycle")
        }
        Spacer(modifier = Modifier.height(16.dp))
        if (cycles.isEmpty()) {
            Text(text = "No cycles found.")
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(cycles) { cycle ->
                    Text(
                        text = "ID: ${cycle.id}, Start: ${cycle.startDateIso}, Flow: ${cycle.flowLevel}, Mood: ${cycle.mood ?: "-"}, Notes: ${cycle.notes ?: "-"}",
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                    Divider()
                }
            }
        }
    }
}
