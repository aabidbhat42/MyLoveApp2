package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.getCyclePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CycleTrackerServiceTest {
    private val service = CycleTrackerService()

    private fun date(value: String): Long =
        LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault())
            .toInstant().toEpochMilli()

    @Test
    fun cycleLengthUsesMedianObservedStartIntervals() {
        // Mirrors the DAO's newest-first ordering; interval lengths are 28, 30 and 32.
        val cycles = listOf(
            Cycle(id = 4, startDate = date("2026-04-01"), endDate = null),
            Cycle(id = 3, startDate = date("2026-02-28"), endDate = null),
            Cycle(id = 2, startDate = date("2026-01-29"), endDate = null),
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = null)
        )
        assertEquals(30, service.estimateCycleLength(cycles))
    }

    @Test
    fun cycleLengthPrioritizesTheSixMostRecentValidIntervals() {
        var start = LocalDate.parse("2025-01-01")
        val cycles = mutableListOf(Cycle(id = 1, startDate = date(start.toString()), endDate = null))
        listOf(60L, 60L, 30L, 30L, 30L, 30L, 30L, 30L).forEachIndexed { index, interval ->
            start = start.plusDays(interval)
            cycles += Cycle(
                id = (index + 2).toLong(),
                startDate = date(start.toString()),
                endDate = null
            )
        }
        assertEquals(30, service.estimateCycleLength(cycles))
    }

    @Test
    fun userBaselineIsUsedUntilTwoObservedIntervalsExist() {
        val cycles = listOf(
            Cycle(id = 2, startDate = date("2026-01-29"), endDate = null),
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = null)
        )
        assertEquals(31, service.estimateCycleLength(cycles, userBaseline = 31))
        assertEquals(28, service.estimateCycleLength(cycles))
    }

    @Test
    fun invalidIntervalsDoNotCreateAnEstimateWithoutBaseline() {
        val cycles = listOf(
            Cycle(id = 2, startDate = date("2026-04-20"), endDate = null),
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = null)
        )
        assertNull(service.estimateCycleLength(cycles))
    }

    @Test
    fun datePickerCivilDateIsPreservedInWesternTimeZone() {
        val selectedDate = LocalDate.parse("2026-01-01")
        val datePickerMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val zone = ZoneId.of("America/Los_Angeles")
        val storedMillis = datePickerMillisToLocalStartOfDay(datePickerMillis, zone)
        assertEquals(selectedDate, Instant.ofEpochMilli(storedMillis).atZone(zone).toLocalDate())
    }

    @Test
    fun midCycleWindowMovesWithUserCycleLengthAndIsLabelledAsAnEstimate() {
        assertEquals(CyclePhase.FOLLICULAR, getCyclePhase(12, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.OVULATION, getCyclePhase(13, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.OVULATION, getCyclePhase(19, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.LUTEAL, getCyclePhase(20, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.FOLLICULAR, getCyclePhase(14, cycleLength = 35, bleedingDays = 5))
        assertNull(getCyclePhase(14, cycleLength = null, bleedingDays = 5))
    }
}
