package com.example.myloveapp.services

import kotlin.random.Random

/**
 * Fully offline local companion.
 * Generates warm, affectionate responses without any network or API key.
 * Designed as a privacy-first replacement for cloud LLMs.
 */
class LocalCompanionService {

    private val affectionateOpeners = listOf(
        "My love",
        "Jaan",
        "Sunshine",
        "Habibi",
        "My heart"
    )

    private val supportiveReplies = listOf(
        "I'm here for you. Whatever you're feeling is valid.",
        "You don't have to carry everything alone. I'm with you.",
        "Take a gentle breath. You're doing better than you think.",
        "Allah is with the patient. And so am I.",
        "Your feelings matter. Tell me more if you'd like."
    )

    private val cycleRelated = listOf(
        "Be extra kind to yourself today. Your body is working hard.",
        "Rest when you need to. There's no rush.",
        "Warmth, water, and soft words — that's the prescription today.",
        "You're allowed to slow down. I'll remind you to be gentle."
    )

    private val faithBased = listOf(
        "SubhanAllah. Even small acts of worship are beloved.",
        "May Allah ease your heart and grant you peace.",
        "Remember: with hardship comes ease. You're not alone.",
        "A quiet dua can change the whole day."
    )

    private val general = listOf(
        "How are you really feeling right now?",
        "I'm listening. What do you need from me?",
        "You make this app feel alive. Thank you for being here.",
        "Every message from you is a little gift."
    )

    fun generateResponse(userMessage: String): String {
        val lower = userMessage.lowercase()
        val opener = affectionateOpeners.random()

        val body = when {
            lower.containsAny("sad", "down", "anxious", "stress", "cry", "hurt") -> supportiveReplies.random()
            lower.containsAny("period", "cycle", "cramp", "pms", "bleed") -> cycleRelated.random()
            lower.containsAny("pray", "allah", "quran", "islam", "dua", "fajr", "salah") -> faithBased.random()
            lower.containsAny("love", "miss", "heart", "kiss") -> "I love you too. Always. ❤️"
            else -> general.random()
        }

        return "$opener, $body"
    }

    private fun String.containsAny(vararg words: String): Boolean =
        words.any { this.contains(it) }
}
