package com.example.myloveapp.ui.cycle

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import java.util.Locale

/**
 * Converts legacy symptom JSON into readable labels without modifying the
 * original value stored in the database. Unknown or malformed formats are
 * preserved as a bounded fallback for inspection.
 */
internal object LegacyRecordFormatter {
    private val valueKeys = setOf("symptom", "name", "type", "label", "title")
    private val ignoredKeys = setOf(
        "intensity", "level", "severity", "date", "timestamp",
        "mood", "notes", "note", "selected", "checked"
    )

    fun formatSymptoms(raw: String?): String? {
        val source = raw?.trim()?.takeIf { it.isNotEmpty() && it != "[]" && it != "null" }
            ?: return null
        return try {
            val labels = linkedSetOf<String>()
            collectSymptoms(JsonParser.parseString(source), labels)
            labels.take(20).joinToString(", ").take(300).ifBlank {
                source.take(300).takeIf { it != "[]" && it != "null" }
            }
        } catch (_: Exception) {
            source.take(300)
        }
    }

    fun formatMood(raw: String?): String? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.let(::humanize)

    private fun collectSymptoms(element: JsonElement, labels: MutableSet<String>) {
        when {
            element.isJsonArray -> element.asJsonArray.forEach { collectSymptoms(it, labels) }
            element.isJsonObject -> {
                val entries = element.asJsonObject.entrySet()
                val namedValue = entries.firstOrNull { (key, value) ->
                    key.lowercase(Locale.ROOT) in valueKeys &&
                        value.isJsonPrimitive && value.asJsonPrimitive.isString &&
                        value.asString.isNotBlank()
                }
                if (namedValue != null) {
                    labels += humanize(namedValue.value.asString)
                    return
                }
                entries.forEach { (key, value) ->
                    when {
                        value.isJsonObject || value.isJsonArray ->
                            collectSymptoms(value, labels)
                        value.isJsonPrimitive && value.asJsonPrimitive.isBoolean &&
                            value.asBoolean ->
                            if (key.lowercase(Locale.ROOT) !in ignoredKeys) labels += humanize(key)
                        value.isJsonPrimitive && value.asJsonPrimitive.isString &&
                            key.lowercase(Locale.ROOT) !in ignoredKeys &&
                            value.asString.isNotBlank() ->
                            labels += humanize(key)
                    }
                }
            }
            element.isJsonPrimitive && element.asJsonPrimitive.isString -> {
                element.asString.trim().takeIf { it.isNotEmpty() }?.let { labels += humanize(it) }
            }
        }
    }

    private fun humanize(value: String): String =
        value.trim()
            .replace('_', ' ')
            .replace('-', ' ')
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
            }
}
