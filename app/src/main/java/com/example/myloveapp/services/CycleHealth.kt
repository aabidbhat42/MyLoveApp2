package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.CyclePhase
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import com.example.myloveapp.data.models.getCyclePhase
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

enum class CalendarMark { PERIOD, PREDICTED, FERTILE, OVULATION, PMS }

data class FertileEstimate(
    val ovulation: LocalDate,
    val windowStart: LocalDate,
    val windowEnd: LocalDate
)

data class CycleVariation(
    val intervals: List<Int>,
    val shortest: Int?,
    val longest: Int?,
    val median: Int?,
    val variesWidely: Boolean
)

data class PhaseMoodCount(val phase: CyclePhase, val mood: MoodType, val count: Int)

data class CycleInsight(
    val variation: CycleVariation,
    val phaseMoods: List<PhaseMoodCount>,
    val frequentSymptoms: List<Pair<String, Int>>,
    val pmsSymptoms: List<Pair<String, Int>>,
    val suggestions: List<String>,
    val summary: String,
    val records: CycleRecordCharts
)

/**
 * A missing end date is not assumed to last until the next period.
 * The current open period stays open. An older incomplete record counts only its start day.
 */
internal fun effectivePeriodEnd(cycle: Cycle, cycles: List<Cycle>, service: CycleTrackerService): LocalDate? {
    cycle.endDate?.let { return service.utcCalendarDate(it) }
    val start = service.utcCalendarDate(cycle.startDate)
    val nextStart = cycles.asSequence()
        .filter { it.id != cycle.id }
        .map { service.utcCalendarDate(it.startDate) }
        .filter { it.isAfter(start) }
        .minOrNull() ?: return null
    return start.takeIf { it.isBefore(nextStart) }
}

internal fun periodRangesOverlap(
    start: LocalDate,
    end: LocalDate?,
    otherStart: LocalDate,
    otherEnd: LocalDate?
): Boolean {
    val endOrOpen = end ?: LocalDate.MAX
    val otherEndOrOpen = otherEnd ?: LocalDate.MAX
    return !start.isAfter(otherEndOrOpen) && !otherStart.isAfter(endOrOpen)
}

fun CycleTrackerService.findOverlappingPeriod(
    cycles: List<Cycle>,
    startDate: Long,
    endDate: Long?,
    excludeCycleId: Long = 0
): Cycle? {
    val start = utcCalendarDate(startDate)
    val end = endDate?.let(::utcCalendarDate)
    return cycles.firstOrNull { other ->
        if (other.id == excludeCycleId) return@firstOrNull false
        periodRangesOverlap(
            start,
            end,
            utcCalendarDate(other.startDate),
            effectivePeriodEnd(other, cycles, this)
        )
    }
}

/** Day cycleLength-14, kept after bleeding. A calendar estimate, not a confirmed ovulation. */
fun CycleTrackerService.estimateOvulation(cycleStart: Long, cycleLength: Int?, bleedingDays: Int?): FertileEstimate? {
    if (cycleLength == null || cycleLength !in 10..90) return null
    val start = utcCalendarDate(cycleStart)
    val earliest = ((bleedingDays ?: 1).coerceAtLeast(1) + 1).coerceAtMost(cycleLength)
    val ovulationDay = (cycleLength - 14).coerceIn(earliest, cycleLength)
    val ovulation = start.plusDays((ovulationDay - 1).toLong())
    val windowStart = ovulation.minusDays(5).let { if (it.isBefore(start)) start else it }
    return FertileEstimate(ovulation, windowStart, ovulation)
}

fun CycleTrackerService.isInPmsWindow(cycleStart: Long, cycleLength: Int?, day: LocalDate): Boolean {
    if (cycleLength == null || cycleLength !in 10..90) return false
    val next = utcCalendarDate(cycleStart).plusDays(cycleLength.toLong())
    val pmsStart = next.minusDays(7)
    return !day.isBefore(pmsStart) && day.isBefore(next)
}

fun CycleTrackerService.recentIntervals(cycles: List<Cycle>): List<Int> {
    val starts = cycles.map { utcCalendarDate(it.startDate) }.distinct().sorted()
    return starts.zipWithNext { previous, current ->
        ChronoUnit.DAYS.between(previous, current).toInt()
    }.filter { it in 10..90 }.takeLast(6)
}

fun CycleTrackerService.cycleVariation(cycles: List<Cycle>, userBaseline: Int? = null): CycleVariation {
    val intervals = recentIntervals(cycles)
    val median = when {
        intervals.size >= 2 -> {
            val sorted = intervals.sorted()
            val middle = sorted.size / 2
            if (sorted.size % 2 == 1) sorted[middle]
            else ((sorted[middle - 1] + sorted[middle]) / 2.0).roundToInt()
        }
        else -> userBaseline?.takeIf { it in 10..90 }
    }
    val variesWidely = intervals.size >= 3 && (intervals.max() - intervals.min() >= 9)
    return CycleVariation(
        intervals = intervals,
        shortest = intervals.minOrNull(),
        longest = intervals.maxOrNull(),
        median = median,
        variesWidely = variesWidely
    )
}

fun CycleTrackerService.marksForDate(
    date: LocalDate,
    cycles: List<Cycle>,
    cycleLength: Int?,
    bleedingDays: Int?,
    today: LocalDate
): Set<CalendarMark> {
    val marks = mutableSetOf<CalendarMark>()
    val latest = cycles.maxByOrNull { it.startDate }
    cycles.forEach { cycle ->
        val start = utcCalendarDate(cycle.startDate)
        val end = effectivePeriodEnd(cycle, cycles, this)
            ?: if (cycle.id == latest?.id) today else start
        if (!date.isBefore(start) && !date.isAfter(end)) marks += CalendarMark.PERIOD
    }
    val current = latest ?: return marks
    val fertile = estimateOvulation(current.startDate, cycleLength, bleedingDays)
    if (fertile != null && !date.isBefore(fertile.windowStart) && !date.isAfter(fertile.windowEnd) && CalendarMark.PERIOD !in marks) {
        marks += if (date == fertile.ovulation) CalendarMark.OVULATION else CalendarMark.FERTILE
    }
    val next = predictNextPeriod(current, cycleLength)?.let(::utcCalendarDate)
    if (next != null && bleedingDays != null) {
        val predictedEnd = next.plusDays((bleedingDays - 1).toLong())
        if (!date.isBefore(next) && !date.isAfter(predictedEnd) && CalendarMark.PERIOD !in marks) {
            marks += CalendarMark.PREDICTED
        }
        if (isInPmsWindow(current.startDate, cycleLength, date) && CalendarMark.PERIOD !in marks && CalendarMark.PREDICTED !in marks) {
            marks += CalendarMark.PMS
        }
    }
    return marks
}

fun buildCycleInsight(
    service: CycleTrackerService,
    cycles: List<Cycle>,
    moods: List<Mood>,
    symptoms: List<Symptom>,
    typicalCycleLength: Int?,
    typicalBleedingDays: Int?
): CycleInsight {
    val variation = service.cycleVariation(cycles, typicalCycleLength)
    val observations = buildMoodCycleObservations(
        cycles, moods, service, typicalCycleLength, typicalBleedingDays
    )
    val phaseMoods = observations.mapNotNull { observation ->
        val phase = getCyclePhase(observation.cycleDay, observation.cycleLength, observation.bleedingDays)
            ?: return@mapNotNull null
        phase to observation.mood.moodType
    }.groupBy({ it.first }, { it.second }).map { (phase, moodsInPhase) ->
        val top = moodsInPhase.groupingBy { it }.eachCount().maxBy { it.value }
        PhaseMoodCount(phase, top.key, top.value)
    }.sortedBy { it.phase.ordinal }

    val symptomCounts = symptoms.groupingBy { symptomLabel(it) }.eachCount()
        .entries.sortedByDescending { it.value }.take(5).map { it.key to it.value }

    val current = cycles.maxByOrNull { it.startDate }
    val length = service.estimateCycleLength(cycles, typicalCycleLength)
    val pmsSymptoms = if (current == null) emptyList() else {
        symptoms.filter { symptom ->
            service.isInPmsWindow(current.startDate, length, service.utcCalendarDate(symptom.date))
        }.groupingBy { symptomLabel(it) }.eachCount()
            .entries.sortedByDescending { it.value }.take(4).map { it.key to it.value }
    }

    val suggestions = careSuggestions(symptoms)
    val records = buildCycleRecordCharts(service, cycles, symptoms)
    val summary = when {
        variation.variesWidely ->
            "Recent cycle lengths vary by ${variation.longest!! - variation.shortest!!} days. Predictions stay approximate, and a longer or shorter cycle can be normal."
        variation.intervals.size >= 2 ->
            "Recent cycles cluster around ${variation.median} days. The next-period date is still an estimate."
        typicalCycleLength != null ->
            "There are not yet two complete cycles, so estimates use your usual length of $typicalCycleLength days."
        else ->
            "Log two period starts to replace a manual estimate with your own cycle gaps."
    }
    return CycleInsight(variation, phaseMoods, symptomCounts, pmsSymptoms, suggestions, summary, records)
}

fun symptomLabel(symptom: Symptom): String =
    if (symptom.symptomType == SymptomType.OTHER) {
        symptom.customLabel?.trim()?.takeIf { it.isNotEmpty() } ?: "Other"
    } else symptom.symptomType.displayName

fun careSuggestions(symptoms: List<Symptom>): List<String> {
    val recent = symptoms.sortedByDescending { it.date }.take(12).map { it.symptomType }.toSet()
    val notes = mutableListOf<String>()
    if (SymptomType.CRAMPS in recent || SymptomType.BACKACHE in recent || SymptomType.PELVIC_PAIN in recent) {
        notes += "Warmth, rest and gentle movement are common ways people ease cramps. This is general self-care, not a diagnosis."
    }
    if (SymptomType.HEADACHE in recent) {
        notes += "A quiet break, water and regular food can help with a headache. Seek care if pain is sudden or severe."
    }
    if (SymptomType.FATIGUE in recent || SymptomType.INSOMNIA in recent) {
        notes += "A steadier sleep window often matters more than pushing through fatigue."
    }
    if (SymptomType.BLOATING in recent || SymptomType.CRAVINGS in recent || SymptomType.NAUSEA in recent) {
        notes += "Smaller meals and fluids are a reasonable comfort step for bloating or nausea."
    }
    if (SymptomType.MOOD_SWINGS in recent) {
        notes += "Mood changes around a cycle are common. Noting them is useful; it does not mean something is wrong."
    }
    if (notes.isEmpty()) {
        notes += "Logging a few symptoms each cycle is enough to see what repeats. Nothing here is a medical diagnosis."
    }
    return notes.take(3)
}
