package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CycleRecordChartsTest {
    private val service = CycleTrackerService()

    private fun date(value: String): Long =
        LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun cycle(id: Long, start: String, end: String? = null) =
        Cycle(id = id, startDate = date(start), endDate = end?.let(::date))

    private fun cramps(cycleId: Long, day: String) = Symptom(
        cycleId = cycleId,
        date = date(day),
        symptomType = SymptomType.CRAMPS,
        intensity = 2
    )

    @Test
    fun crampsOnTheFirstTwoPeriodDaysAreStatedOnlyForTheSameCycle() {
        val cycles = listOf(
            cycle(1, "2026-01-01", "2026-01-05"),
            cycle(2, "2026-01-29", "2026-02-03")
        )
        val oneCycle = buildCycleRecordCharts(
            service,
            cycles,
            listOf(cramps(1, "2026-01-01"), cramps(1, "2026-01-02"))
        )
        assertTrue(oneCycle.statements.contains("Cramps were logged on the first two period days."))

        val splitAcrossCycles = buildCycleRecordCharts(
            service,
            cycles,
            listOf(cramps(1, "2026-01-01"), cramps(2, "2026-01-30"))
        )
        assertFalse(splitAcrossCycles.statements.any { it.contains("first two period days") })

        val twoCycles = buildCycleRecordCharts(
            service,
            cycles,
            listOf(
                cramps(1, "2026-01-01"),
                cramps(1, "2026-01-02"),
                cramps(2, "2026-01-29"),
                cramps(2, "2026-01-30")
            )
        )
        assertTrue(
            twoCycles.statements.contains("Cramps were logged on the first two period days in 2 cycles.")
        )
    }

    @Test
    fun aDayAfterThePeriodEndsDoesNotCountAsPeriodDayTwo() {
        val charts = buildCycleRecordCharts(
            service,
            listOf(cycle(1, "2026-01-01", "2026-01-01")),
            listOf(cramps(1, "2026-01-01"), cramps(1, "2026-01-02"))
        )
        assertFalse(charts.statements.any { it.contains("first two period days") })
    }

    @Test
    fun chartsUseSavedLengthsAndDoNotInventAnOpenPeriod() {
        val charts = buildCycleRecordCharts(
            service,
            listOf(
                cycle(1, "2026-01-01", "2026-01-05"),
                cycle(2, "2026-01-29", "2026-02-03"),
                cycle(3, "2026-03-02", null)
            ),
            emptyList()
        )
        assertEquals(listOf(28, 32), charts.cycleLengths.map { it.days })
        assertEquals(listOf(5, 6), charts.periodLengths.map { it.days })
        assertTrue(charts.statements.contains("Recorded gaps between period starts run from 28 to 32 days."))
        assertTrue(charts.statements.contains("Completed periods lasted 5–6 days."))
        assertTrue(charts.statements.contains("One period has no end date, so its length is not charted."))
        assertFalse(charts.statements.any { it.contains("predict") || it.contains("usually") })
    }

    @Test
    fun aNineDayGapIsNotShownAsACycleLength() {
        val charts = buildCycleRecordCharts(
            service,
            listOf(
                cycle(1, "2026-01-01", "2026-01-04"),
                cycle(2, "2026-01-10", "2026-01-13")
            ),
            emptyList()
        )
        assertTrue(charts.cycleLengths.isEmpty())
        assertTrue(charts.statements.contains(
            "One gap between period starts is outside 10–90 days, so it is not shown as a cycle length."
        ))
    }

    @Test
    fun oneSymptomLogIsCountedButNotCalledTheMostLogged() {
        val charts = buildCycleRecordCharts(
            service,
            listOf(cycle(1, "2026-01-01", "2026-01-04")),
            listOf(cramps(1, "2026-01-01"))
        )
        assertEquals(1, charts.symptomCounts.single().count)
        assertFalse(charts.statements.any { it.contains("most logged") })
    }

    @Test
    fun emptyRecordsProduceNoSentences() {
        val charts = buildCycleRecordCharts(service, emptyList(), emptyList())
        assertTrue(charts.cycleLengths.isEmpty())
        assertTrue(charts.periodLengths.isEmpty())
        assertTrue(charts.symptomCounts.isEmpty())
        assertTrue(charts.statements.isEmpty())
    }
}
