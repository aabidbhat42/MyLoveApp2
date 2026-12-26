package com.example.myloveapp.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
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
            .first { it.workName == CYCLE_PERIOD_REMINDER }.delayMillis
        assertEquals(Duration.ofHours(1).toMillis(), indiaDelay)
        assertEquals(
            Duration.between(
                losAngeles,
                LocalDate.parse("2026-03-09").atTime(9, 0).atZone(ZoneId.of("America/Los_Angeles"))
            ).toMillis(),
            usDelay
        )
        assertTrue(usDelay != indiaDelay)
    }

    @Test
    fun pastPeriodAndClockMovedPastTheMorningAreNotScheduled() {
        val afterMorning = ZonedDateTime.of(2026, 3, 9, 9, 0, 0, 0, zone)
        val afterPeriod = ZonedDateTime.of(2026, 3, 11, 8, 0, 0, 0, zone)
        assertTrue(
            planCycleReminders(afterMorning, true, false, true, LocalDate.parse("2026-03-10"), false)
                .none { it.workName == CYCLE_PERIOD_REMINDER }
        )
        assertTrue(
            planCycleReminders(afterPeriod, true, false, true, LocalDate.parse("2026-03-10"), false)
                .none { it.workName == CYCLE_PERIOD_REMINDER }
        )
    }

    @Test
    fun eveningLogAtTheExactBoundaryWaitsUntilTheNextDay() {
        val now = ZonedDateTime.of(2026, 3, 1, 20, 0, 0, 0, zone)
        val reminder = planCycleReminders(now, true, false, true, null, false).single()
        assertEquals(Duration.ofDays(1).toMillis(), reminder.delayMillis)
        assertTrue(reminder.delayMillis > 60_000)
    }

    @Test
    fun eachPlanHasOneFutureWorkPerKind() {
        val now = ZonedDateTime.of(2026, 3, 1, 8, 0, 0, 0, zone)
        val planned = planCycleReminders(now, true, false, true, LocalDate.parse("2026-03-10"), true)
        assertEquals(listOf(CYCLE_LOG_REMINDER, CYCLE_PERIOD_REMINDER), planned.map { it.workName })
        assertEquals(planned.size, planned.map { it.workName }.toSet().size)
        assertTrue(planned.all { it.delayMillis > 0 })
        assertFalse(planned.any { it.workName.startsWith("notification_") })
        val period = planned.first { it.workName == CYCLE_PERIOD_REMINDER }
        assertTrue(period.message.contains("estimate"))
        assertTrue(period.message.contains("not a diagnosis"))
    }

    @Test
    fun daylightSavingTransitionsUseTheZoneDuration() {
        val newYork = ZoneId.of("America/New_York")
        val spring = ZonedDateTime.of(2026, 3, 8, 1, 30, 0, 0, newYork)
        val springLog = planCycleReminders(spring, true, false, true, null, false).single()
        val springTarget = LocalDate.of(2026, 3, 8).atTime(20, 0).atZone(newYork)
        assertEquals(Duration.between(spring, springTarget).toMillis(), springLog.delayMillis)
        assertTrue(springLog.delayMillis < Duration.ofHours(19).toMillis())

        val autumn = ZonedDateTime.of(2026, 11, 1, 0, 30, 0, 0, newYork)
        val autumnLog = planCycleReminders(autumn, true, false, true, null, false).single()
        val autumnTarget = LocalDate.of(2026, 11, 1).atTime(20, 0).atZone(newYork)
        assertEquals(Duration.between(autumn, autumnTarget).toMillis(), autumnLog.delayMillis)
        assertTrue(autumnLog.delayMillis > Duration.ofHours(19).plusMinutes(30).toMillis())
    }

    @Test
    fun deliverySkipsAClockJumpAndARevokedPermission() {
        assertFalse(shouldDeliverScheduledReminder(1_000, 5_000_000, true, true))
        assertFalse(shouldDeliverScheduledReminder(5_000_000, 1_000, true, false))
        assertFalse(shouldDeliverScheduledReminder(5_000_000, 1_000, false, true))
        assertTrue(shouldDeliverScheduledReminder(5_000_000, 1_000, true, true))
        assertTrue(shouldDeliverScheduledReminder(5_000_000, 0, true, true))
    }

    @Test
    fun lockScreenTextDoesNotNameTheCycle() {
        val (title, message) = cycleReminderLockScreenText()
        assertFalseCycleWords("$title $message".lowercase())
    }

    private fun assertFalseCycleWords(text: String) {
        listOf("period", "cycle", "pms", "bleed", "ovulation").forEach { word ->
            assertTrue(text, !text.contains(word))
        }
    }
}
