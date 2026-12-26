package com.example.myloveapp.ui.cycle

import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodHistoryAssociationTest {
    @Test
    fun editingMoodKeepsOriginalDateCycleAndPrimaryKey() {
        val original = Mood(
            id = 88L,
            cycleId = 12L,
            date = 1_767_225_600_000L,
            moodType = MoodType.RELAXED,
            notes = "original note",
            sleepHours = 7.5f,
            stressLevel = 2
        )

        val updated = original.withEdits(
            moodType = MoodType.ANXIOUS,
            notes = "updated note",
            sleepHours = 5f,
            stressLevel = 4
        )

        assertEquals(original.id, updated.id)
        assertEquals(original.cycleId, updated.cycleId)
        assertEquals(original.date, updated.date)
        assertEquals(MoodType.ANXIOUS, updated.moodType)
        assertEquals("updated note", updated.notes)
    }
}
