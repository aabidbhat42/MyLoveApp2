package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class MoodPredictionServiceTest {
    private val tracker = CycleTrackerService()

    private fun date(value: String): Long =
        LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun historicalEntriesUseTheLengthOfTheirOwnIrregularCycle() {
        val cycles = listOf(
            Cycle(id = 1, startDate = date("2026-01-01"), endDate = null),
            Cycle(id = 2, startDate = date("2026-01-21"), endDate = null),
            Cycle(id = 3, startDate = date("2026-03-02"), endDate = null),
            Cycle(id = 4, startDate = date("2026-03-22"), endDate = null),
            Cycle(id = 5, startDate = date("2026-04-11"), endDate = null)
        )
        val moods = listOf(
            Mood(id = 1, cycleId = 1, date = date("2026-01-10"), moodType = MoodType.HAPPY),
            Mood(id = 2, cycleId = 2, date = date("2026-01-30"), moodType = MoodType.ANXIOUS),
            Mood(id = 3, cycleId = 2, date = date("2026-01-31"), moodType = MoodType.ANXIOUS),
            Mood(id = 4, cycleId = 3, date = date("2026-03-12"), moodType = MoodType.HAPPY),
            Mood(id = 5, cycleId = 4, date = date("2026-04-01"), moodType = MoodType.HAPPY)
        )

        val observations = buildMoodCycleObservations(
            cycles = cycles,
            moods = moods,
            cycleTrackerService = tracker,
            typicalCycleLength = 28,
            typicalBleedingDays = 5
        )
        assertEquals(listOf(20, 40, 40, 20, 20), observations.map { it.cycleLength })

        val predictor = MoodPredictionService()
        predictor.trainModel(observations)
        // Cycle day 10 is a mid-cycle window for 20-day cycles and follicular
        // for the 40-day cycle. The older shared-median implementation learned
        // all five entries as mid-cycle and selected HAPPY here.
        assertEquals(
            MoodType.ANXIOUS,
            predictor.predictMood(cycleDay = 10, cycleLength = 40, bleedingDays = 5)?.first
        )
    }

    @Test
    fun newCycleDoesNotChangeTheStoredCycleAssociationOfOldMoodRecords() {
        val first = Cycle(id = 8, startDate = date("2026-01-01"), endDate = date("2026-01-04"))
        val added = Cycle(id = 9, startDate = date("2026-02-01"), endDate = null)
        val mood = Mood(id = 30, cycleId = first.id, date = date("2026-01-03"), moodType = MoodType.RELAXED)
        val observations = buildMoodCycleObservations(
            cycles = listOf(first, added),
            moods = listOf(mood),
            cycleTrackerService = tracker,
            typicalCycleLength = 28,
            typicalBleedingDays = 5
        )
        assertEquals(1, observations.size)
        assertEquals(first.id, observations.single().mood.cycleId)
        assertEquals(date("2026-01-03"), observations.single().mood.date)
        assertEquals(31, observations.single().cycleLength)
    }

    @Test
    fun moodOutsideItsLinkedCycleIsKeptInHistoryButNotUsedForPhaseLearning() {
        val first = Cycle(id = 8, startDate = date("2026-01-01"), endDate = null)
        val second = Cycle(id = 9, startDate = date("2026-02-01"), endDate = null)
        val afterNextStart = Mood(
            id = 30,
            cycleId = first.id,
            date = date("2026-02-01"),
            moodType = MoodType.RELAXED
        )
        val observations = buildMoodCycleObservations(
            cycles = listOf(first, second),
            moods = listOf(afterNextStart),
            cycleTrackerService = tracker,
            typicalCycleLength = 28,
            typicalBleedingDays = 5
        )
        assertNull(observations.singleOrNull())
    }

    @Test
    fun predictionWaitsForFiveValidCycleLinkedMoodEntries() {
        val predictor = MoodPredictionService()
        val moods = (1L..4L).map { id ->
            Mood(id = id, cycleId = 1, date = date("2026-01-01"), moodType = MoodType.HAPPY)
        }
        predictor.trainModel(moods, listOf(1, 2, 3, 4), 28, 5)
        assertNull(predictor.predictMood(cycleDay = 10, cycleLength = 28, bleedingDays = 5))

        val fifth = Mood(id = 5, cycleId = 1, date = date("2026-01-01"), moodType = MoodType.HAPPY)
        predictor.trainModel(moods + fifth, listOf(1, 2, 3, 4, 5), 28, 5)
        assertNotNull(predictor.predictMood(cycleDay = 10, cycleLength = 28, bleedingDays = 5))
    }
}
