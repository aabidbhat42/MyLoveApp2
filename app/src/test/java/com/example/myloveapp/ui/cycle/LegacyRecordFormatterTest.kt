package com.example.myloveapp.ui.cycle

import org.junit.Assert.assertEquals
import org.junit.Test

class LegacyRecordFormatterTest {
    @Test
    fun formatsArrayOfSymptomNames() {
        assertEquals(
            "Cramps, Headache",
            LegacyRecordFormatter.formatSymptoms("""["cramps","headache"]""")
        )
    }

    @Test
    fun formatsSelectedKeysFromBooleanMap() {
        assertEquals(
            "Cramps, Bloating",
            LegacyRecordFormatter.formatSymptoms("""{"cramps":true,"bloating":true,"fatigue":false}""")
        )
    }

    @Test
    fun formatsNamedSymptomObjectsAndIgnoresMetadata() {
        assertEquals(
            "Backache",
            LegacyRecordFormatter.formatSymptoms("""[{"symptom":"backache","intensity":3}]""")
        )
    }

    @Test
    fun omitsEmptySymptomCollections() {
        assertEquals(null, LegacyRecordFormatter.formatSymptoms("[]"))
        assertEquals(null, LegacyRecordFormatter.formatSymptoms("  "))
    }

    @Test
    fun preservesMalformedLegacyTextAsFallback() {
        assertEquals(
            "cramps, headache",
            LegacyRecordFormatter.formatSymptoms("cramps, headache")
        )
    }

    @Test
    fun humanizesLegacyMoodValues() {
        assertEquals("Low Energy", LegacyRecordFormatter.formatMood("low_energy"))
    }
}
