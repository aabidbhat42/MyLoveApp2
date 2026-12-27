package com.example.myloveapp.services

import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.CyclePhase
import kotlin.random.Random

/**
 * Service for generating adaptive, empathetic messages
 * Based on predicted mood, cycle phase, and user patterns
 * 
 * Messages are:
 * - Natural and affectionate
 * - Empathetic and supportive
 * - Phase-appropriate
 * - Mood-adaptive
 */
class MessageGeneratorService {
    
    companion object {
        private const val TAG = "MessageGeneratorService"
    }
    
    private val random = Random.Default
    
    /**
     * Generate a personalized message based on mood and phase
     * 
     * @param moodType Predicted or logged mood
     * @param phase Current cycle phase
     * @param cycleDay Current day in cycle
     * @return Personalized message string
     */
    fun generateMessage(
        moodType: MoodType,
        phase: CyclePhase,
        cycleDay: Int
    ): String {
        val messages = getMessagesForMoodAndPhase(moodType, phase, cycleDay)
        return messages.random(random)
    }
    
    /**
     * Get morning encouragement message
     * Called daily to provide support
     */
    fun getMorningEncouragement(phase: CyclePhase, cycleDay: Int): String {
        return when (phase) {
            CyclePhase.MENSTRUAL -> listOf(
                "Good morning, my love 🌸 Take it slow today — your body's doing important work 💕",
                "Morning, beautiful 💫 This is your rest and recovery time. Be gentle with yourself 🌙",
                "Rise slow, my love 🌅 You're doing great — listen to what your body needs today 💧"
            ).random(random)
            
            CyclePhase.FOLLICULAR -> listOf(
                "Good morning, sunshine! 🌞 Your energy is building — perfect time for new beginnings ✨",
                "Morning, beautiful! 🦋 This phase is great for creativity and planning. You've got this! 💪",
                "Rise and shine, my love ☀️ Fresh energy is flowing — make the most of it! 🌸"
            ).random(random)
            
            CyclePhase.OVULATION -> listOf(
                "Good morning, my love 🌷 This is an approximate mid-cycle window; listen to what your body needs today 💕",
                "Morning, beautiful 🌼 Cycle timing can vary, so take today at your own pace ✨",
                "Rise gently, my love 🌸 Your cycle estimate is only a guide; be kind to yourself today 💫"
            ).random(random)
            
            CyclePhase.LUTEAL -> listOf(
                "Good morning, my love 🌙 Be patient with yourself today — your body is preparing 💕",
                "Morning, beautiful 💜 Take things at your own pace — self-care is important today 🧘",
                "Rise gently, my love 🌊 Listen to your needs and honor your feelings today 🤗"
            ).random(random)
        }
    }
    
    /**
     * Get messages based on mood and phase combination
     */
    private fun getMessagesForMoodAndPhase(
        moodType: MoodType,
        phase: CyclePhase,
        cycleDay: Int
    ): List<String> {
        return when (moodType) {
            MoodType.LOW_ENERGY -> when (phase) {
                CyclePhase.MENSTRUAL -> listOf(
                    "Rest and hydrate, my love 💧 Your body's doing a lot today — take it easy 💕",
                    "Low energy is normal right now, beautiful 🌙 Rest is exactly what you need ✨",
                    "Be gentle with yourself today, my love 💫 Your body needs rest — honor that 💜"
                )
                CyclePhase.FOLLICULAR -> listOf(
                    "Even with lower energy, you're building strength, my love 💪 Small steps matter 🌸",
                    "Take it slow, beautiful 🌊 Your energy will return soon — be patient with yourself 💕",
                    "Rest when needed, my love ✨ Your body is preparing for the energy ahead 🌙"
                )
                CyclePhase.OVULATION -> listOf(
                    "Listen to your body, my love 💧 Even in this energetic phase, rest when you need it 🌸",
                    "It's okay to slow down, beautiful 💫 Take care of yourself first always 💕"
                )
                CyclePhase.LUTEAL -> listOf(
                    "Rest is crucial right now, my love 🌙 Your body is doing important work — honor that 💜",
                    "Low energy is completely normal, beautiful 💕 Be patient and gentle with yourself 🌸"
                )
            }
            
            MoodType.ANXIOUS -> listOf(
                "I'm here with you, my love 💕 Breathe deeply — this feeling will pass 🌊",
                "Anxiety is valid, beautiful ✨ Take a moment to ground yourself. You're safe 💫",
                "Your feelings are real, my love 🌸 It's okay to feel anxious — I'm here for you 🤗"
            )
            
            MoodType.IRRITABLE -> listOf(
                "Irritation is understandable right now, my love 💜 Give yourself space and grace 🌙",
                "It's okay to feel irritable, beautiful 💕 Your feelings are valid — take care of yourself ✨",
                "Be gentle with yourself, my love 🌸 Irritation is often a sign to slow down 💫"
            )
            
            MoodType.EMOTIONAL -> listOf(
                "Your emotions are valid and real, my love 💜 Allow yourself to feel what you need to 🌊",
                "It's okay to be emotional, beautiful 💕 Your feelings matter — honor them ✨",
                "Feel your feelings, my love 🌸 I'm here with you through it all 🤗"
            )
            
            MoodType.HAPPY -> when (phase) {
                CyclePhase.FOLLICULAR, CyclePhase.OVULATION -> listOf(
                    "You're glowing, my love! ✨ Perfect time to channel that happy energy 🌈",
                    "So happy to see you happy, beautiful! 💎 Your positive energy is contagious 💫",
                    "You're radiating joy today, my love! 🌺 Embrace it fully! 🌸"
                )
                else -> listOf(
                    "So glad you're feeling happy, my love! 💕 Savor this moment ✨",
                    "Your happiness is beautiful, beautiful! 🌟 I'm here celebrating with you 💫"
                )
            }
            
            MoodType.RELAXED -> listOf(
                "You're in a peaceful place, my love 💙 Enjoy this calm — you deserve it 🌊",
                "So good to see you relaxed, beautiful ✨ This peace looks beautiful on you 💕",
                "Relaxation suits you, my love 🌸 Keep honoring that calm energy 💫"
            )
            
            MoodType.CONFIDENT -> listOf(
                "You're powerful and capable, my love! 💪 That confidence is everything ✨",
                "Your confidence is beautiful, beautiful! 🌟 You've got this! 💫",
                "So proud of your confidence, my love! 🌺 You're amazing! 🌈"
            )
            
            MoodType.TIRED -> listOf(
                "Rest is not weakness, my love 💤 It's wisdom — give yourself permission 🌙",
                "Tiredness is valid, beautiful 💕 Rest when you need to — I'm here 💜",
                "Take time to recharge, my love 🌸 Your body is asking for what it needs 💫"
            )
            
            MoodType.FOCUSED -> listOf(
                "Your focus is powerful, my love! 🎯 Channel this energy wisely ✨",
                "So good to see you focused, beautiful! 💎 Use this clarity well 🌟",
                "Your concentration is impressive, my love! 🌈 Make the most of this mental space 💫"
            )
            
            MoodType.MELANCHOLY -> listOf(
                "Melancholy days are real, my love 💜 I'm here with you through this 🌊",
                "It's okay to feel melancholy, beautiful 💕 Your feelings are valid ✨",
                "Gentle hugs, my love 🤗 Melancholy can be beautiful too — feel what you need 🌙"
            )
        }
    }
    
    /**
     * Generate phase-specific insight message
     */
    fun getPhaseInsight(phase: CyclePhase): String {
        return when (phase) {
            CyclePhase.MENSTRUAL -> "You're in your menstrual phase — a time for rest and renewal 💕"
            CyclePhase.FOLLICULAR -> "Follicular phase: great time for creativity and new projects! 🌸"
            CyclePhase.OVULATION -> "Mid-cycle estimate: calendar timing is approximate and cannot confirm ovulation."
            CyclePhase.LUTEAL -> "Luteal phase: preparation time. Be gentle with yourself 🌙"
        }
    }
}

