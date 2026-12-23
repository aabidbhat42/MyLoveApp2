package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class CycleTrackerServiceTest {
    private val service = CycleTrackerService()

    private fun date(value: String): Long =
        LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()

    @Test
    fun averageCycleLengthUsesChronologicalStartDateIntervals() {
        // Mirrors the DAO's newest-first ordering.
        val cycles = listOf(
            Cycle(id = 3, startDate = date("2026-02-28"), endDate = date("2026-03-04")),
            Cycle(id = 2, startDate = date("2026-01-29"), endDate = date("2026-02-02")),
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = date("2026-01-05"))
        )

        assertEquals(29, service.calculateAverageCycleLength(cycles))
    }

    @Test
    fun averageCycleLengthDefaultsWhenThereIsOnlyOneCycle() {
        val cycles = listOf(
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = date("2026-01-05"))
        )

        assertEquals(28, service.calculateAverageCycleLength(cycles))
    }

    @Test
    fun averageCycleLengthIgnoresIntervalsOutsideSupportedRange() {
        val cycles = listOf(
            Cycle(id = 2, startDate = date("2026-04-01"), endDate = null),
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = null)
        )

        assertEquals(28, service.calculateAverageCycleLength(cycles))
    }
}
