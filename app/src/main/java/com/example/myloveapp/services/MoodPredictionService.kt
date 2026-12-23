package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.getCyclePhase
import java.time.Instant
import java.time.ZoneOffset

/** A mood paired with dates and the cycle estimate that applied to that cycle. */
data class MoodCycleObservation(
    val mood: Mood,
    val cycleDay: Int,
    val cycleLength: Int?,
    val bleedingDays: Int?
)

/**
 * Builds observations without borrowing today's cycle estimate for historical entries.
 * Entries keep their stored cycleId; a record outside its linked cycle's interval is
 * excluded from phase learning instead of being shifted into another cycle.
 */
internal fun buildMoodCycleObservations(
    cycles: List<Cycle>,
    moods: List<Mood>,
    cycleTrackerService: CycleTrackerService,
    typicalCycleLength: Int?,
    typicalBleedingDays: Int?
): List<MoodCycleObservation> {
    val cyclesById = cycles.associateBy { it.id }
    return moods.mapNotNull { mood ->
        val cycle = cyclesById[mood.cycleId] ?: return@mapNotNull null
        val moodDate = Instant.ofEpochMilli(mood.date).atZone(ZoneOffset.UTC).toLocalDate()
        val cycleStart = Instant.ofEpochMilli(cycle.startDate).atZone(ZoneOffset.UTC).toLocalDate()
        val nextStart = cycles.asSequence()
            .filter { it.id != cycle.id }
            .map { Instant.ofEpochMilli(it.startDate).atZone(ZoneOffset.UTC).toLocalDate() }
            .filter { it.isAfter(cycleStart) }
            .minOrNull()
        if (nextStart != null && !moodDate.isBefore(nextStart)) return@mapNotNull null

        val cycleDay = cycleTrackerService.getCycleDayAtDate(cycle.startDate, mood.date)
            ?: return@mapNotNull null
        MoodCycleObservation(
            mood = mood,
            cycleDay = cycleDay,
            cycleLength = cycleTrackerService.cycleLengthForCycle(
                cycle,
                cycles,
                typicalCycleLength
            ),
            bleedingDays = cycleTrackerService.getRecordedBleedingDays(cycle)
                ?: typicalBleedingDays
        )
    }
}

/** Learns a light on-device mood pattern from the user's logged entries. */
class MoodPredictionService {
    companion object {
        private const val MIN_TRAINING_DATA = 5
    }

    private var patternWeights = mutableMapOf<String, Double>()
    private var trainedEntryCount = 0

    /** Each entry is classified with the cycle length that applies to its own cycle. */
    fun trainModel(observations: List<MoodCycleObservation>) {
        patternWeights.clear()
        trainedEntryCount = 0
        if (observations.size < MIN_TRAINING_DATA) {
            return
        }

        observations.groupingBy { it.mood.moodType }.eachCount().forEach { (mood, amount) ->
            patternWeights["base_${mood.name}"] = amount.toDouble() / observations.size
        }

        observations.mapNotNull { observation ->
            getCyclePhase(
                observation.cycleDay,
                observation.cycleLength,
                observation.bleedingDays
            )?.let { it to observation.mood.moodType }
        }.groupBy({ it.first }, { it.second }).forEach { (phase, entries) ->
            entries.groupingBy { it }.eachCount().forEach { (mood, amount) ->
                patternWeights["${phase.name}_${mood.name}"] = amount.toDouble() / entries.size
            }
        }

        trainedEntryCount = observations.size
    }

    /** Kept for callers that intentionally train against one shared cycle length. */
    fun trainModel(
        moods: List<Mood>,
        cycleDays: List<Int>,
        cycleLength: Int?,
        bleedingDays: Int?
    ) {
        val count = minOf(moods.size, cycleDays.size)
        trainModel((0 until count).map { index ->
            MoodCycleObservation(moods[index], cycleDays[index], cycleLength, bleedingDays)
        })
    }

    fun predictMood(
        cycleDay: Int,
        sleepHours: Float? = null,
        stressLevel: Int? = null,
        cycleLength: Int? = null,
        bleedingDays: Int? = null
    ): Pair<MoodType, Double>? {
        if (trainedEntryCount < MIN_TRAINING_DATA) return null

        val phase = getCyclePhase(cycleDay, cycleLength, bleedingDays)
        val scores = MoodType.entries.associateWith { moodType ->
            val base = patternWeights["base_${moodType.name}"] ?: 0.0
            val phaseWeight = phase?.let { patternWeights["${it.name}_${moodType.name}"] ?: 0.0 } ?: 0.0
            var score = base * if (phase == null) 1.0 else 0.7
            if (phase != null) score += phaseWeight * 0.3
            if (sleepHours != null && sleepHours < 6f &&
                moodType in listOf(MoodType.TIRED, MoodType.LOW_ENERGY)
            ) score += 0.1
            if (stressLevel != null && stressLevel >= 4 &&
                moodType in listOf(MoodType.ANXIOUS, MoodType.IRRITABLE, MoodType.EMOTIONAL)
            ) score += 0.1
            score
        }
        val predicted = scores.maxByOrNull { it.value }?.key ?: return null
        val sum = scores.values.sum().coerceAtLeast(0.01)
        val confidence = (scores.getValue(predicted) / sum).coerceIn(0.0, 1.0)
        return predicted to confidence
    }

    fun getConfidenceLevel(dataCount: Int): String = when {
        dataCount < MIN_TRAINING_DATA -> "Learning your patterns"
        dataCount < 10 -> "Early pattern ($dataCount entries)"
        else -> "Based on $dataCount logged moods"
    }
}
