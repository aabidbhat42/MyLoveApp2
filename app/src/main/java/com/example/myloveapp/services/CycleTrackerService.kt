package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CycleDisplay
import com.example.myloveapp.data.models.getCyclePhase
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** DatePickerState exposes dates at UTC midnight; preserve that civil date. */
internal fun datePickerMillisToLocalStartOfDay(
    selectedMillis: Long,
    zone: ZoneId = ZoneId.systemDefault()
): Long {
    val selectedDate = Instant.ofEpochMilli(selectedMillis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
    return selectedDate.atStartOfDay(zone).toInstant().toEpochMilli()
}

internal fun localDateToDatePickerMillis(
    date: LocalDate,
    zone: ZoneId = ZoneId.systemDefault()
): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Service for observed cycle days and clearly marked calendar estimates. */
class CycleTrackerService {
    fun getCurrentCycleDay(cycleStartDate: Long): Int? =
        getCycleDayAtDate(cycleStartDate, System.currentTimeMillis())

    fun getCycleDayAtDate(cycleStartDate: Long, date: Long): Int? {
        val zone = ZoneId.systemDefault()
        val cycleStart = Instant.ofEpochMilli(cycleStartDate).atZone(zone).toLocalDate()
        val eventDate = Instant.ofEpochMilli(date).atZone(zone).toLocalDate()
        return (ChronoUnit.DAYS.between(cycleStart, eventDate).toInt() + 1).takeIf { it > 0 }
    }

    /** Uses a user's baseline until enough observed intervals are available. */
    fun estimateCycleLength(cycles: List<Cycle>, userBaseline: Int? = null): Int? {
        val zone = ZoneId.systemDefault()
        val starts = cycles
            .map { Instant.ofEpochMilli(it.startDate).atZone(zone).toLocalDate() }
            .distinct()
            .sorted()
        // Recent intervals are more useful for the next estimate than a lifetime average.
        val intervals = starts.zipWithNext { previous, current ->
            ChronoUnit.DAYS.between(previous, current).toInt()
        }.filter { it in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS }
            .takeLast(6)
            .sorted()

        if (intervals.size >= 2) {
            val middle = intervals.size / 2
            return if (intervals.size % 2 == 1) intervals[middle]
            else ((intervals[middle - 1] + intervals[middle]) / 2.0).roundToInt()
        }
        if (userBaseline != null && userBaseline in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS) return userBaseline
        return intervals.singleOrNull()
    }

    fun predictNextPeriod(currentCycle: Cycle, cycleLength: Int?): Long? {
        if (cycleLength == null || cycleLength !in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS) {
            return null
        }
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(currentCycle.startDate).atZone(zone).toLocalDate()
        return start.plusDays(cycleLength.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun getCycleDisplay(
        currentCycle: Cycle,
        cycleLength: Int?,
        bleedingDays: Int?
    ): CycleDisplay? {
        val currentDay = getCurrentCycleDay(currentCycle.startDate) ?: return null
        return CycleDisplay(
            cycle = currentCycle,
            currentDay = currentDay,
            phase = getCyclePhase(currentDay, cycleLength, bleedingDays),
            nextPeriodPrediction = predictNextPeriod(currentCycle, cycleLength)
        )
    }

    fun isDateInCycle(date: Long, cycle: Cycle): Boolean {
        val zone = ZoneId.systemDefault()
        val checkDate = Instant.ofEpochMilli(date).atZone(zone).toLocalDate()
        val startDate = Instant.ofEpochMilli(cycle.startDate).atZone(zone).toLocalDate()
        if (checkDate.isBefore(startDate)) return false
        val endDate = cycle.endDate?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        return endDate == null || !checkDate.isAfter(endDate)
    }

    fun getCycleForDate(date: Long, cycles: List<Cycle>): Cycle? =
        cycles.firstOrNull { isDateInCycle(date, it) }

    private companion object {
        const val MIN_VALID_INTERVAL_DAYS = 10
        const val MAX_VALID_INTERVAL_DAYS = 90
    }
}
