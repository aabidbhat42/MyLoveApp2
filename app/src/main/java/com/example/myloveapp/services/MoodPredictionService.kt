package com.example.myloveapp.services

import android.util.Log
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.getCyclePhase

/** Learns a light on-device mood pattern from the user's logged entries. */
class MoodPredictionService {
    companion object {
        private const val TAG = "MoodPredictionService"
        private const val MIN_TRAINING_DATA = 5
    }

    private var patternWeights = mutableMapOf<String, Double>()
    private var trainedEntryCount = 0

    fun trainModel(
        moods: List<Mood>,
        cycleDays: List<Int>,
        cycleLength: Int?,
        bleedingDays: Int?
    ) {
        patternWeights.clear()
        trainedEntryCount = 0
        if (moods.size < MIN_TRAINING_DATA) {
            Log.d(TAG, "Not enough mood entries for a personal pattern")
            return
        }

        val count = minOf(moods.size, cycleDays.size)
        if (count < MIN_TRAINING_DATA) return
        val paired = (0 until count).map { moods[it] to cycleDays[it] }
        paired.groupingBy { it.first.moodType }.eachCount().forEach { (mood, amount) ->
            patternWeights["base_${mood.name}"] = amount.toDouble() / paired.size
        }

        paired.mapNotNull { (mood, day) ->
            getCyclePhase(day, cycleLength, bleedingDays)?.let { it to mood.moodType }
        }.groupBy({ it.first }, { it.second }).forEach { (phase, entries) ->
            entries.groupingBy { it }.eachCount().forEach { (mood, amount) ->
                patternWeights["${phase.name}_${mood.name}"] = amount.toDouble() / entries.size
            }
        }

        trainedEntryCount = paired.size
        Log.d(TAG, "Personal mood pattern trained with $trainedEntryCount entries")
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
        Log.d(TAG, "Personal mood pattern estimate: $predicted (${(confidence * 100).toInt()}%)")
        return predicted to confidence
    }

    fun getConfidenceLevel(dataCount: Int): String = when {
        dataCount < MIN_TRAINING_DATA -> "Learning your patterns"
        dataCount < 10 -> "Early pattern ($dataCount entries)"
        else -> "Based on $dataCount logged moods"
    }
}
