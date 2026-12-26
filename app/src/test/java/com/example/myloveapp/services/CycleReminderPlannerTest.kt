package com.example.myloveapp.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class CycleReminderPlannerTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun disabledOrBlockedNotificationsScheduleNothing() {
        val now = ZonedDateTime.of(2026, 3, 1, 8, 0, 0, 0, zone)
        assertTrue(planCycleReminders(now, enabled = false, discreet = true, notificationsAllowed = true, nextPeriod = LocalDate.parse("2026-03-10"), inPmsWindow = false).isEmpty())
        assertTrue(planCycleReminders(now, enabled = true, discreet = true, notificationsAllowed = false, nextPeriod = LocalDate.parse("2026-03-10"), inPmsWindow = false).isEmpty())
    }

    @Test
    fun discreetTextOmitsCycleWordsAndACorrectionMovesTheEstimate() {
        val now = ZonedDateTime.of(2026, 3, 1, 8, 0, 0, 0, zone)
        val first = planCycleReminders(now, true, true, true, LocalDate.parse("2026-03-10"), false)
        val corrected = planCycleReminders(now, true, true, true, LocalDate.parse("2026-03-12"), false)
        val firstPeriod = first.first { it.workName == CYCLE_PERIOD_REMINDER }
        val correctedPeriod = corrected.first { it.workName == CYCLE_PERIOD_REMINDER }
        assertTrue(correctedPeriod.delayMillis > firstPeriod.delayMillis)
        first.forEach { reminder ->
            val text = "${reminder.title} ${reminder.message}".lowercase()
            assertFalseCycleWords(text)
        }
    }

    @Test
    fun logReminderMovesToTheNextLocalEveningAfterItHasFired() {
        val before = ZonedDateTime.of(2026, 3, 1, 19, 0, 0, 0, zone)
        val after = ZonedDateTime.of(2026, 3, 1, 20, 5, 0, 0, zone)
        val evening = planCycleReminders(before, true, false, true, null, false).single()
        val nextEvening = planCycleReminders(after, true, false, true, null, false).single()
        assertTrue(evening.delayMillis < nextEvening.delayMillis)
        assertEquals("Cycle log", evening.title)
    }

    @Test
    fun timeZoneChangeUsesTheNewLocalMorning() {
        val kolkata = ZonedDateTime.of(2026, 3, 9, 8, 0, 0, 0, zone)
        val losAngeles = kolkata.withZoneSameInstant(ZoneId.of("America/Los_Angeles"))
        val indiaDelay = planCycleReminders(kolkata, true, true, true, LocalDate.parse("2026-03-10"), true)
            .first { it.workName == CYCLE_PERIOD_REMINDER }.delayMillis
        val usDelay = planCycleReminders(losAngeles, true, true, true, LocalDate.parse("2026-03-10"), true)
            .filter { it.workName == CYCLE_PERIOD_REMINDER }
        assertTrue(indiaDelay > 0)
        assertTrue(usDelay.isEmpty() || usDelay.single().delayMillis != indiaDelay)
    }

    private fun assertFalseCycleWords(text: String) {
        listOf("period", "cycle", "pms", "bleed", "ovulation").forEach { word ->
            assertTrue(text, !text.contains(word))
        }
    }
}
