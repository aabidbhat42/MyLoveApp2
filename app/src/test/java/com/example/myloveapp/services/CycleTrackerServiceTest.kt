package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.getCyclePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import com.example.myloveapp.services.CalendarMark
import com.example.myloveapp.services.buildCycleInsight
import com.example.myloveapp.services.estimateOvulation
import com.example.myloveapp.services.findOverlappingPeriod
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import com.example.myloveapp.services.isInPmsWindow

class CycleTrackerServiceTest {
    private val service = CycleTrackerService()

    private fun date(value: String): Long =
        LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun cycle(id: Long, start: String, end: String? = null) =
        Cycle(id = id, startDate = date(start), endDate = end?.let(::date))

    @Test
    fun irregularCyclesUseMedianForCurrentEstimateAndObservedLengthForEachPastCycle() {
        // Intervals are 20, 40, 20 and 20 days; the history is deliberately irregular.
        val cycles = listOf(
            cycle(5, "2026-04-11"),
            cycle(4, "2026-03-22"),
            cycle(3, "2026-03-02"),
            cycle(2, "2026-01-21"),
            cycle(1, "2026-01-01")
        )
        assertEquals(20, service.estimateCycleLength(cycles))
        assertEquals(20, service.cycleLengthForCycle(cycles.last(), cycles))
        assertEquals(40, service.cycleLengthForCycle(cycles[3], cycles))
        assertEquals(20, service.cycleLengthForCycle(cycles[2], cycles))
    }

    @Test
    fun baselineIsUsedUntilTwoValidObservedIntervalsExist() {
        val oneInterval = listOf(cycle(2, "2026-01-31"), cycle(1, "2026-01-01"))
        assertEquals(34, service.estimateCycleLength(oneInterval, userBaseline = 34))
        assertNull(service.estimateCycleLength(oneInterval))
        assertNull(service.estimateCycleLength(listOf(cycle(1, "2026-01-01"))))
    }

    @Test
    fun invalidIntervalsAreIgnoredAndDoNotBecomeHistoricalCycleLengths() {
        val cycles = listOf(
            cycle(4, "2026-07-10"), // 91 days after the previous start is invalid
            cycle(3, "2026-04-10"),
            cycle(2, "2026-01-10"), // 90 days is valid
            cycle(1, "2026-01-01")  // 9 days is invalid
        )
        assertEquals(90, service.cycleLengthForCycle(cycles[2], cycles))
        assertNull(service.cycleLengthForCycle(cycles[1], cycles))
        assertNull(service.estimateCycleLength(cycles))
        assertEquals(30, service.estimateCycleLength(cycles, userBaseline = 30))
    }

    @Test
    fun fewerThanTwoValidIntervalsUsesBaselineRatherThanOneObservedInterval() {
        val cycles = listOf(cycle(2, "2026-01-29"), cycle(1, "2026-01-01"))
        assertEquals(31, service.estimateCycleLength(cycles, userBaseline = 31))
    }

    @Test
    fun datePickerAndStoredCalendarDatesRemainStableAcrossTimeZones() {
        val selectedDate = LocalDate.parse("2026-01-01")
        val datePickerMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val originalZone = java.util.TimeZone.getDefault()
        try {
            listOf("America/Los_Angeles", "Asia/Tokyo", "Pacific/Auckland").forEach { zoneName ->
                java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone(zoneName))
                val canonical = datePickerMillisToUtcDateMillis(datePickerMillis)
                assertEquals(datePickerMillis, canonical)
                assertEquals(1, service.getCycleDayAtDate(canonical, canonical))
                assertEquals(selectedDate, Instant.ofEpochMilli(canonical).atZone(ZoneOffset.UTC).toLocalDate())
            }
        } finally {
            java.util.TimeZone.setDefault(originalZone)
        }
    }

    @Test
    fun legacyLocalMidnightIsNormalizedToTheSameCivilDate() {
        val localDate = LocalDate.parse("2026-01-01")
        listOf("America/Los_Angeles", "Asia/Kolkata", "Pacific/Auckland").forEach { zoneName ->
            val sourceZone = ZoneId.of(zoneName)
            val oldTimestamp = localDate.atStartOfDay(sourceZone).toInstant().toEpochMilli()
            assertEquals(
                localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                legacyLocalTimestampToUtcDateMillis(oldTimestamp, sourceZone)
            )
        }
    }

    @Test
    fun dueTodayAndOverdueDaysDoNotShowLutealPhase() {
        val current = cycle(1, "2026-03-01")
        val dueToday = service.getCycleDisplay(
            current,
            cycleLength = 28,
            bleedingDays = 5,
            today = LocalDate.parse("2026-03-29")
        )!!
        assertNull(dueToday.phase)
        assertFalse(dueToday.isEstimatedPeriodOverdue)

        val overdue = service.getCycleDisplay(
            current,
            cycleLength = 28,
            bleedingDays = 5,
            today = LocalDate.parse("2026-03-30")
        )!!
        assertNull(overdue.phase)
        assertTrue(overdue.isEstimatedPeriodOverdue)
        assertEquals(date("2026-03-29"), overdue.nextPeriodPrediction)
    }

    @Test
    fun setupUpdatesExistingCycleEndWithoutChangingItsId() {
        val existing = cycle(42, "2026-01-01", "2026-01-04")
        val changed = service.planInitialCycle(
            existingCycles = listOf(existing),
            startDate = existing.startDate,
            endDate = date("2026-01-05"),
            typicalCycleLength = 30
        )
        assertNotNull(changed.cycleToUpdate)
        assertEquals(42L, changed.cycleToUpdate?.id)
        assertEquals(date("2026-01-05"), changed.cycleToUpdate?.endDate)

        val reopened = service.planInitialCycle(
            existingCycles = listOf(existing),
            startDate = existing.startDate,
            endDate = null,
            typicalCycleLength = 30
        )
        assertEquals(42L, reopened.cycleToUpdate?.id)
        assertNull(reopened.cycleToUpdate?.endDate)
    }

    @Test
    fun setupLeavesMatchingCycleAloneWhenInputsAlreadyMatch() {
        val existing = cycle(42, "2026-01-01", "2026-01-04").copy(avgLength = 30)
        val plan = service.planInitialCycle(
            listOf(existing), existing.startDate, existing.endDate, typicalCycleLength = 30
        )
        assertNull(plan.error)
        assertNull(plan.cycleToInsert)
        assertNull(plan.cycleToUpdate)
    }

    @Test
    fun setupRejectsAnEditedEndDateThatOverlapsAnotherCycle() {
        val existing = cycle(42, "2026-01-01", "2026-01-04")
        val next = cycle(43, "2026-01-05", "2026-01-08")
        val plan = service.planInitialCycle(
            listOf(existing, next), existing.startDate, date("2026-01-05"), typicalCycleLength = 30
        )
        assertNotNull(plan.error)
        assertNull(plan.cycleToUpdate)
    }

    @Test
    fun aCycleHasNoInventedLengthWhenNoBaselineOrObservedHistoryExists() {
        assertEquals(0, Cycle(startDate = date("2026-01-01"), endDate = null).avgLength)
        assertNull(service.estimateCycleLength(listOf(cycle(1, "2026-01-01"))))
    }

    @Test
    fun midCycleWindowMovesWithLengthAndIsOnlyAnEstimate() {
        assertEquals(CyclePhase.FOLLICULAR, getCyclePhase(12, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.OVULATION, getCyclePhase(13, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.OVULATION, getCyclePhase(19, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.LUTEAL, getCyclePhase(20, cycleLength = 28, bleedingDays = 5))
        assertEquals(CyclePhase.FOLLICULAR, getCyclePhase(14, cycleLength = 35, bleedingDays = 5))
        assertNull(getCyclePhase(14, cycleLength = null, bleedingDays = 5))
        assertNull(getCyclePhase(29, cycleLength = 28, bleedingDays = 5))
    }

    @Test
    fun fertileWindowIsFiveDaysBeforeEstimatedOvulationAndDoesNotClaimCertainty() {
        val estimate = service.estimateOvulation(date("2026-03-01"), cycleLength = 28, bleedingDays = 5)!!
        assertEquals(LocalDate.parse("2026-03-14"), estimate.ovulation)
        assertEquals(LocalDate.parse("2026-03-09"), estimate.windowStart)
        assertEquals(estimate.ovulation, estimate.windowEnd)
    }

    @Test
    fun anOlderOpenPeriodDoesNotBlockALaterSeparatePeriod() {
        val olderOpen = cycle(1, "2026-01-01")
        val later = cycle(2, "2026-01-29", "2026-02-03")
        assertNull(
            service.findOverlappingPeriod(
                cycles = listOf(olderOpen, later),
                startDate = date("2026-02-26"),
                endDate = null
            )
        )
        assertNull(
            service.findOverlappingPeriod(
                cycles = listOf(olderOpen, later),
                startDate = date("2026-01-10"),
                endDate = date("2026-01-12")
            )
        )
        val incompleteGap = service.marksForDate(
            LocalDate.parse("2026-01-15"),
            listOf(olderOpen, later),
            cycleLength = 28,
            bleedingDays = 5,
            today = LocalDate.parse("2026-02-10")
        )
        assertTrue(CalendarMark.PERIOD !in incompleteGap)
        assertNotNull(
            service.findOverlappingPeriod(
                cycles = listOf(later),
                startDate = date("2026-02-02"),
                endDate = null
            )
        )
    }

    @Test
    fun wideRecentGapsAreMarkedVariableAndLoggedDaysStayDistinct() {
        val cycles = listOf(
            cycle(4, "2026-03-22"),
            cycle(3, "2026-03-02", "2026-03-06"),
            cycle(2, "2026-01-21", "2026-01-26"),
            cycle(1, "2026-01-01", "2026-01-05")
        )
        assertTrue(service.cycleVariation(cycles, userBaseline = 28).variesWidely)
        val logged = service.marksForDate(
            LocalDate.parse("2026-01-03"),
            cycles,
            cycleLength = 28,
            bleedingDays = 5,
            today = LocalDate.parse("2026-03-25")
        )
        assertTrue(CalendarMark.PERIOD in logged)
        assertTrue(buildCycleInsight(service, cycles, emptyList(), emptyList(), 28, 5).summary.contains("vary"))
    }

    @Test
    fun phasePmsAndCycleDayStayOnTheCivilDate() {
        assertEquals(CyclePhase.MENSTRUAL, getCyclePhase(1, 28, 5))
        assertEquals(CyclePhase.FOLLICULAR, getCyclePhase(6, 28, 5))
        assertNull(getCyclePhase(29, 28, 5))
        val start = date("2026-03-01")
        assertFalse(service.isInPmsWindow(start, 28, LocalDate.parse("2026-03-21")))
        assertTrue(service.isInPmsWindow(start, 28, LocalDate.parse("2026-03-22")))
        assertFalse(service.isInPmsWindow(start, 28, LocalDate.parse("2026-03-29")))
        val original = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Kolkata"))
            assertEquals(LocalDate.parse("2026-03-01"), service.utcCalendarDate(start))
            assertEquals(1, service.getCycleDayForDate(start, LocalDate.parse("2026-03-01")))
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }

    @Test
    fun insightsUseStoredMoodsAndSpottingDoesNotCreateAPeriod() {
        val cycles = listOf(cycle(1, "2026-03-01", "2026-03-05"))
        val mood = Mood(
            id = 4,
            cycleId = 1,
            date = date("2026-03-02"),
            moodType = MoodType.ANXIOUS
        )
        val spotting = Symptom(
            id = 9,
            cycleId = 1,
            date = date("2026-03-03"),
            symptomType = SymptomType.SPOTTING,
            intensity = 1
        )
        val insight = buildCycleInsight(service, cycles, listOf(mood), listOf(spotting), 28, 5)
        assertEquals(MoodType.ANXIOUS, insight.phaseMoods.single().mood)
        assertEquals(1, insight.phaseMoods.single().count)
        assertEquals(listOf("Spotting" to 1), insight.frequentSymptoms)
        assertEquals(1, cycles.size)
    }
}
