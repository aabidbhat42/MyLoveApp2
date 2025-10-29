package com.example.myloveapp.services

import android.util.Log
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.getCyclePhase
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Simple ML-based mood prediction service
 * 
 * Uses a basic linear regression and pattern matching approach
 * to predict mood based on:
 * - Cycle day
 * - Historical patterns
 * - Symptoms
 * - Sleep and stress (if available)
 * 
 * This is a simplified on-device ML model that learns incrementally
 * as more user data is added.
 */
class MoodPredictionService {
    
    companion object {
        private const val TAG = "MoodPredictionService"
        private const val MIN_TRAINING_DATA = 5 // Minimum entries needed for predictions
    }
    
    // Training data: pattern learning from user's history
    private var patternWeights = mutableMapOf<String, Double>()
    
    /**
     * Train the model with historical mood data
     * This is called whenever new data is added (incremental learning)
     * 
     * @param moods Historical mood entries
     * @param cycleDays Corresponding cycle days for each mood
     */
    fun trainModel(moods: List<Mood>, cycleDays: List<Int>) {
        if (moods.size < MIN_TRAINING_DATA) {
            Log.d(TAG, "Not enough data for training (need at least $MIN_TRAINING_DATA entries)")
            return
        }
        
        try {
            // Extract features and build pattern weights
            val moodCounts = mutableMapOf<MoodType, Int>()
            val cycleDayPatterns = mutableMapOf<Int, MutableList<MoodType>>()
            
            moods.forEachIndexed { index, mood ->
                // Count mood frequency
                moodCounts[mood.moodType] = moodCounts.getOrDefault(mood.moodType, 0) + 1
                
                // Track patterns by cycle day
                if (index < cycleDays.size) {
                    val day = cycleDays[index]
                    if (!cycleDayPatterns.containsKey(day)) {
                        cycleDayPatterns[day] = mutableListOf()
                    }
                    cycleDayPatterns[day]?.add(mood.moodType)
                }
            }
            
            // Calculate weights based on frequency and patterns
            val totalMoods = moods.size.toDouble()
            moodCounts.forEach { (moodType, count) ->
                val weight = count / totalMoods
                patternWeights["base_${moodType.name}"] = weight
            }
            
            // Build cycle day patterns
            cycleDayPatterns.forEach { (day, moodList) ->
                val phase = getCyclePhase(day)
                val phaseName = phase.name
                
                moodList.forEach { moodType ->
                    val key = "${phaseName}_${moodType.name}"
                    val currentWeight = patternWeights.getOrDefault(key, 0.0)
                    patternWeights[key] = currentWeight + (1.0 / moodList.size)
                }
            }
            
            Log.d(TAG, "Model trained with ${moods.size} entries. Pattern weights: ${patternWeights.size}")
            
        } catch (e: Exception) {
            Log.e(TAG, "Error training model: ${e.message}", e)
        }
    }
    
    /**
     * Predict mood for a given cycle day
     * 
     * @param cycleDay Current day in cycle (1-28+)
     * @param sleepHours Optional sleep hours
     * @param stressLevel Optional stress level (1-5)
     * @return Predicted mood type with confidence score
     */
    fun predictMood(
        cycleDay: Int,
        sleepHours: Float? = null,
        stressLevel: Int? = null
    ): Pair<MoodType, Double> {
        val phase = getCyclePhase(cycleDay)
        val phaseName = phase.name
        
        // Calculate scores for each mood type
        val moodScores = mutableMapOf<MoodType, Double>()
        
        MoodType.entries.forEach { moodType ->
            var score = 0.0
            
            // Base probability from historical data
            val baseWeight = patternWeights.getOrDefault("base_${moodType.name}", 0.0)
            score += baseWeight * 0.4 // 40% weight on base pattern
            
            // Phase-specific pattern
            val phaseWeight = patternWeights.getOrDefault("${phaseName}_${moodType.name}", 0.0)
            score += phaseWeight * 0.4 // 40% weight on phase pattern
            
            // Adjust based on cycle day position
            // Certain moods are more likely at specific cycle positions
            val dayFactor = getDayBasedFactor(cycleDay, moodType)
            score += dayFactor * 0.2 // 20% weight on day position
            
            // Adjust for sleep if available
            sleepHours?.let {
                if (it < 6.0 && moodType in listOf(MoodType.TIRED, MoodType.LOW_ENERGY, MoodType.IRRITABLE)) {
                    score += 0.1
                }
            }
            
            // Adjust for stress if available
            stressLevel?.let {
                if (it >= 4 && moodType in listOf(MoodType.ANXIOUS, MoodType.IRRITABLE, MoodType.EMOTIONAL)) {
                    score += 0.15
                }
            }
            
            moodScores[moodType] = score
        }
        
        // Find mood with highest score
        val predictedMood = moodScores.maxByOrNull { it.value }?.key 
            ?: MoodType.RELAXED // Fallback if no prediction
        
        // Calculate confidence (normalize scores)
        val maxScore = moodScores.values.maxOrNull() ?: 1.0
        val confidence = (maxScore / moodScores.values.sum().coerceAtLeast(0.01)).coerceIn(0.0, 1.0)
        
        Log.d(TAG, "Predicted mood: $predictedMood with confidence: ${(confidence * 100).toInt()}%")
        
        return Pair(predictedMood, confidence)
    }
    
    /**
     * Get day-based factor for mood prediction
     * Certain moods are more likely at specific cycle positions
     */
    private fun getDayBasedFactor(cycleDay: Int, moodType: MoodType): Double {
        return when (moodType) {
            MoodType.LOW_ENERGY, MoodType.TIRED -> {
                // More likely during menstrual (days 1-5) and late luteal
                if (cycleDay in 1..5 || cycleDay >= 24) 0.15 else 0.0
            }
            MoodType.HAPPY, MoodType.CONFIDENT -> {
                // More likely during follicular and ovulation
                if (cycleDay in 6..16) 0.15 else 0.0
            }
            MoodType.ANXIOUS, MoodType.EMOTIONAL -> {
                // More likely during luteal phase
                if (cycleDay >= 17) 0.15 else 0.0
            }
            else -> 0.0
        }
    }
    
    /**
     * Get confidence level based on amount of training data
     */
    fun getConfidenceLevel(dataCount: Int): String {
        return when {
            dataCount < MIN_TRAINING_DATA -> "Low (< 5 entries)"
            dataCount < 10 -> "Moderate (${dataCount} entries)"
            dataCount < 30 -> "Good (${dataCount} entries)"
            else -> "High (${dataCount} entries)"
        }
    }
    
    /**
     * Reset model weights (for privacy/clean slate)
     */
    fun resetModel() {
        patternWeights.clear()
        Log.d(TAG, "Model reset")
    }
}


