package com.example.myloveapp.services

import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Symptom
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class DatedLength(val start: LocalDate, val days: Int)

data class SymptomCount(val label: String, val count: Int)

/**
 * Charts and sentences drawn only from saved cycles and symptoms.
 * Gaps outside 10–90 days and bleeding outside 1–15 days are omitted, not guessed.
 * An open period is never assigned a length.
 */
data class CycleRecordCharts(
    val cycleLengths: List<DatedLength>,
    val periodLengths: List<DatedLength>,
    val symptomCounts: List<SymptomCount>,
    val statements: List<String>
)

private const val MAX_CHART_BARS = 12

fun buildCycleRecordCharts(
    service: CycleTrackerService,
    cycles: List<Cycle>,
    symptoms: List<Symptom>
): CycleRecordCharts {
    val uniqueCycles = cycles.distinctBy { it.id }
    val starts = uniqueCycles.map { service.utcCalendarDate(it.startDate) }.distinct().sorted()
    val allGaps = mutableListOf<DatedLength>()
    var excludedGaps = 0
    for (index in 0 until starts.size - 1) {
        val days = ChronoUnit.DAYS.between(starts[index], starts[index + 1]).toInt()
        if (days in 10..90) allGaps += DatedLength(starts[index], days)
        else if (days > 0) excludedGaps += 1
    }

    val chartedPeriods = uniqueCycles.mapNotNull { cycle ->
        service.getRecordedBleedingDays(cycle)?.let { days ->
            DatedLength(service.utcCalendarDate(cycle.startDate), days)
        }
    }.sortedBy { it.start }
    val openPeriods = uniqueCycles.count { it.endDate == null }
    val unchartedClosed = uniqueCycles.count { cycle ->
        cycle.endDate != null && service.getRecordedBleedingDays(cycle) == null
    }

    val symptomCountsAll = symptoms.groupingBy { symptomLabel(it) }.eachCount()
        .entries
        .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        .map { SymptomCount(it.key, it.value) }

    val statements = mutableListOf<String>()
    gapStatements(allGaps, excludedGaps, statements)
    periodStatements(chartedPeriods, openPeriods, unchartedClosed, statements)
    symptomStatements(symptomCountsAll, statements)
    firstTwoDayStatements(service, uniqueCycles, symptoms, statements)

    return CycleRecordCharts(
        cycleLengths = allGaps.takeLast(MAX_CHART_BARS),
        periodLengths = chartedPeriods.takeLast(MAX_CHART_BARS),
        symptomCounts = symptomCountsAll.take(MAX_CHART_BARS),
        statements = statements
    )
}

private fun gapStatements(
    gaps: List<DatedLength>,
    excludedGaps: Int,
    statements: MutableList<String>
) {
    if (gaps.isNotEmpty()) {
        val days = gaps.map { it.days }
        statements += if (days.distinct().size == 1) {
            val length = days.first()
            when (days.size) {
                1 -> "One recorded gap between period starts is $length days."
                2 -> "Both recorded gaps between period starts are $length days."
                else -> "All ${days.size} recorded gaps between period starts are $length days."
            }
        } else {
            "Recorded gaps between period starts run from ${days.min()} to ${days.max()} days."
        }
    }
    if (gaps.size > MAX_CHART_BARS) {
        statements += "Only the latest $MAX_CHART_BARS gaps are charted."
    }
    if (excludedGaps == 1) {
        statements += "One gap between period starts is outside 10–90 days, so it is not shown as a cycle length."
    } else if (excludedGaps > 1) {
        statements += "$excludedGaps gaps between period starts are outside 10–90 days, so they are not shown as cycle lengths."
    }
}

private fun periodStatements(
    periods: List<DatedLength>,
    openPeriods: Int,
    unchartedClosed: Int,
    statements: MutableList<String>
) {
    if (periods.isNotEmpty()) {
        val days = periods.map { it.days }
        if (days.distinct().size == 1) {
            val length = days.first()
            val word = if (length == 1) "day" else "days"
            statements += when {
                unchartedClosed > 0 -> "Every charted period lasted $length $word."
                days.size == 1 -> "The one completed period lasted $length $word."
                days.size == 2 -> "Both completed periods lasted $length $word."
                else -> "Every completed period lasted $length $word."
            }
        } else {
            val low = days.min()
            val high = days.max()
            statements += if (unchartedClosed > 0) {
                "Charted periods lasted $low–$high days."
            } else {
                "Completed periods lasted $low–$high days."
            }
        }
    }
    if (periods.size > MAX_CHART_BARS) {
        statements += "Only the latest $MAX_CHART_BARS completed periods are charted."
    }
    if (unchartedClosed == 1) {
        statements += "One completed period is outside 1–15 days, so its length is not charted."
    } else if (unchartedClosed > 1) {
        statements += "$unchartedClosed completed periods are outside 1–15 days, so their lengths are not charted."
    }
    if (openPeriods == 1) {
        statements += "One period has no end date, so its length is not charted."
    } else if (openPeriods > 1) {
        statements += "$openPeriods periods have no end date, so their lengths are not charted."
    }
}

private fun symptomStatements(counts: List<SymptomCount>, statements: MutableList<String>) {
    val top = counts.firstOrNull() ?: return
    if (top.count < 2) return
    val tied = counts.filter { it.count == top.count }
    statements += if (tied.size == 1) {
        "The most logged symptom is ${top.label}, ${top.count} times."
    } else {
        "The most logged symptoms are ${joinAnd(tied.map { it.label })}, ${top.count} times each."
    }
    if (counts.size > MAX_CHART_BARS) {
        statements += "Only the $MAX_CHART_BARS most logged symptoms are charted."
    }
}

private fun firstTwoDayStatements(
    service: CycleTrackerService,
    cycles: List<Cycle>,
    symptoms: List<Symptom>,
    statements: MutableList<String>
) {
    val labels = symptoms.map { symptomLabel(it) }.distinct().sorted()
    for (label in labels) {
        val logs = symptoms.filter { symptomLabel(it) == label }
        var hits = 0
        for (cycle in cycles) {
            val end = cycle.endDate?.let(service::utcCalendarDate)
            fun onDay(day: Int) = logs.any { symptom ->
                symptom.cycleId == cycle.id &&
                    service.getCycleDayAtDate(cycle.startDate, symptom.date) == day &&
                    (end == null || !service.utcCalendarDate(symptom.date).isAfter(end))
            }
            if (onDay(1) && onDay(2)) hits += 1
        }
        if (hits > 0) statements += firstTwoDaysSentence(label, hits)
    }
}

private fun firstTwoDaysSentence(label: String, hits: Int): String {
    val verb = if (usesWere(label)) "were" else "was"
    val base = "$label $verb logged on the first two period days"
    return if (hits == 1) "$base." else "$base in $hits cycles."
}

private fun usesWere(label: String): Boolean =
    label == "Mood swings" || label == "Appetite changes" || label.endsWith("s")

private fun joinAnd(labels: List<String>): String = when (labels.size) {
    0 -> ""
    1 -> labels[0]
    2 -> "${labels[0]} and ${labels[1]}"
    else -> labels.dropLast(1).joinToString(", ") + " and " + labels.last()
}
