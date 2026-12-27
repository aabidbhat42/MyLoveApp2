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

/** Calendar dates are stored as UTC midnight so their day does not drift with travel. */
internal fun datePickerMillisToUtcDateMillis(selectedMillis: Long): Long {
    val date = Instant.ofEpochMilli(selectedMillis).atZone(ZoneOffset.UTC).toLocalDate()
    return date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

internal fun localDateToUtcDateMillis(date: LocalDate): Long =
    date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** v5 stored cycle and symptom/mood dates as local timestamps; preserve their local day. */
internal fun legacyLocalTimestampToUtcDateMillis(
    timestamp: Long,
    sourceZone: ZoneId = ZoneId.systemDefault()
): Long {
    val date = Instant.ofEpochMilli(timestamp).atZone(sourceZone).toLocalDate()
    return localDateToUtcDateMillis(date)
}

data class InitialCyclePlan(
    val cycleToInsert: Cycle? = null,
    val cycleToUpdate: Cycle? = null,
    val error: String? = null
)

/** Service for observed cycle days, record validation, and calendar estimates. */
class CycleTrackerService {
    fun getCurrentCycleDay(
        cycleStartDate: Long,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): Int? = getCycleDayForDate(cycleStartDate, today)

    /** Both values are stable UTC-midnight calendar dates. */
    fun getCycleDayAtDate(cycleStartDate: Long, eventDate: Long): Int? =
        getCycleDayForDate(cycleStartDate, utcDate(eventDate))

    fun getCycleDayForDate(cycleStartDate: Long, eventDate: LocalDate): Int? {
        val cycleStart = utcDate(cycleStartDate)
        return (ChronoUnit.DAYS.between(cycleStart, eventDate).toInt() + 1).takeIf { it > 0 }
    }

    /**
     * Historical cycles use the interval to their next observed period start.
     * Only the latest cycle may use a personal baseline or recent-history estimate.
     */
    fun cycleLengthForCycle(
        cycle: Cycle,
        cycles: List<Cycle>,
        userBaseline: Int? = null
    ): Int? {
        val cycleStart = utcDate(cycle.startDate)
        val nextStart = cycles.asSequence()
            .filter { it.id != cycle.id }
            .map { utcDate(it.startDate) }
            .filter { it.isAfter(cycleStart) }
            .minOrNull()

        if (nextStart != null) {
            val observed = ChronoUnit.DAYS.between(cycleStart, nextStart).toInt()
            return observed.takeIf { it in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS }
        }
        return estimateCycleLength(cycles, userBaseline)
    }

    /** Uses the median of up to six recent observed intervals, with a baseline before that. */
    fun estimateCycleLength(cycles: List<Cycle>, userBaseline: Int? = null): Int? {
        val starts = cycles.map { utcDate(it.startDate) }.distinct().sorted()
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
        return userBaseline?.takeIf { it in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS }
    }

    /**
     * Reconciles first-use inputs with imported/existing history. A matching period
     * keeps its primary key; a changed end date updates that row after overlap checks.
     */
    fun planInitialCycle(
        existingCycles: List<Cycle>,
        startDate: Long,
        endDate: Long?,
        typicalCycleLength: Int
    ): InitialCyclePlan {
        val start = utcDate(startDate)
        val end = endDate?.let(::utcDate)
        if (end != null && end.isBefore(start)) {
            return InitialCyclePlan(error = "Period end date cannot be before its start date.")
        }

        val matching = existingCycles.firstOrNull { utcDate(it.startDate) == start }
        val candidate = matching?.copy(
            endDate = end?.let(::localDateToUtcDateMillis),
            avgLength = typicalCycleLength
        ) ?: Cycle(
            startDate = localDateToUtcDateMillis(start),
            endDate = end?.let(::localDateToUtcDateMillis),
            avgLength = typicalCycleLength
        )

        val overlaps = existingCycles.any { other ->
            if (matching?.id == other.id) return@any false
            val otherStart = utcDate(other.startDate)
            val otherEnd = other.endDate?.let(::utcDate) ?: LocalDate.MAX
            val candidateEnd = end ?: LocalDate.MAX
            !start.isAfter(otherEnd) && !otherStart.isAfter(candidateEnd)
        }
        if (overlaps) {
            return InitialCyclePlan(error = "This period overlaps another record. Check History.")
        }

        if (matching == null) return InitialCyclePlan(cycleToInsert = candidate)
        if (matching.startDate == candidate.startDate &&
            matching.endDate?.let(::utcDate) == end &&
            matching.avgLength == typicalCycleLength
        ) {
            return InitialCyclePlan()
        }
        return InitialCyclePlan(cycleToUpdate = candidate)
    }

    /** Returns an observed bleeding duration only when it falls in the supported range. */
    fun getRecordedBleedingDays(cycle: Cycle): Int? {
        val end = cycle.endDate ?: return null
        val days = ChronoUnit.DAYS.between(utcDate(cycle.startDate), utcDate(end)).toInt() + 1
        return days.takeIf { it in 1..15 }
    }

    fun predictNextPeriod(currentCycle: Cycle, cycleLength: Int?): Long? {
        if (cycleLength == null || cycleLength !in MIN_VALID_INTERVAL_DAYS..MAX_VALID_INTERVAL_DAYS) {
            return null
        }
        return localDateToUtcDateMillis(utcDate(currentCycle.startDate).plusDays(cycleLength.toLong()))
    }

    fun getCycleDisplay(
        currentCycle: Cycle,
        cycleLength: Int?,
        bleedingDays: Int?,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault())
    ): CycleDisplay? {
        val currentDay = getCurrentCycleDay(currentCycle.startDate, today) ?: return null
        val nextPeriod = predictNextPeriod(currentCycle, cycleLength)
        val nextPeriodDate = nextPeriod?.let(::utcDate)
        val overdue = nextPeriodDate?.isBefore(today) == true
        val dueOrPast = nextPeriodDate?.let { !it.isAfter(today) } == true
        return CycleDisplay(
            cycle = currentCycle,
            currentDay = currentDay,
            phase = if (dueOrPast) null else getCyclePhase(currentDay, cycleLength, bleedingDays),
            nextPeriodPrediction = nextPeriod,
            isEstimatedPeriodOverdue = overdue
        )
    }

    /** Date and cycle endpoints are stable UTC-midnight calendar dates. */
    fun isDateInCycle(date: Long, cycle: Cycle): Boolean {
        val checkDate = utcDate(date)
        val startDate = utcDate(cycle.startDate)
        if (checkDate.isBefore(startDate)) return false
        val endDate = cycle.endDate?.let(::utcDate)
        return endDate == null || !checkDate.isAfter(endDate)
    }

    fun getCycleForDate(date: Long, cycles: List<Cycle>): Cycle? =
        cycles.firstOrNull { isDateInCycle(date, it) }

    private fun utcDate(timestamp: Long): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(ZoneOffset.UTC).toLocalDate()

    fun utcCalendarDate(timestamp: Long): LocalDate = utcDate(timestamp)

    private companion object {
        const val MIN_VALID_INTERVAL_DAYS = 10
        const val MAX_VALID_INTERVAL_DAYS = 90
    }
}
