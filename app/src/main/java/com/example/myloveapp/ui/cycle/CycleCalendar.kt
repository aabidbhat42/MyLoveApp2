package com.example.myloveapp.ui.cycle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.getDisplayName
import com.example.myloveapp.services.CalendarMark
import com.example.myloveapp.services.CycleInsight
import com.example.myloveapp.services.CycleRecordCharts
import com.example.myloveapp.services.CycleTrackerService
import com.example.myloveapp.services.DatedLength
import com.example.myloveapp.services.SymptomCount
import com.example.myloveapp.services.marksForDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

@Composable
fun CycleMonthCalendar(
    cycles: List<Cycle>,
    cycleLength: Int?,
    bleedingDays: Int?,
    modifier: Modifier = Modifier
) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now(ZoneId.systemDefault())
    val service = remember { CycleTrackerService() }
    val weekFields = remember { WeekFields.of(Locale.getDefault()) }
    val firstOfMonth = month.atDay(1)
    val leadingBlanks = (firstOfMonth.dayOfWeek.value - weekFields.firstDayOfWeek.value + 7) % 7
    val days = month.lengthOfMonth()

    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹") }
                Text(
                    "${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${month.year}",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { month = month.plusMonths(1) }) { Text("›") }
            }
            Text(
                "Logged periods are solid. Predicted days, the fertile window and PMS days are estimates.",
                fontSize = 12.sp,
                color = Color.Gray
            )
            val labels = (0 until 7).map { offset ->
                weekFields.firstDayOfWeek.plus(offset.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault())
            }
            Row(modifier = Modifier.fillMaxWidth()) {
                labels.forEach { label ->
                    Text(label, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 12.sp)
                }
            }
            val cells = leadingBlanks + days
            val rows = (cells + 6) / 7
            for (row in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (column in 0 until 7) {
                        val index = row * 7 + column
                        val dayNumber = index - leadingBlanks + 1
                        if (dayNumber !in 1..days) {
                            Spacer(modifier = Modifier.weight(1f).height(36.dp))
                        } else {
                            val date = month.atDay(dayNumber)
                            val marks = service.marksForDate(date, cycles, cycleLength, bleedingDays, today)
                            DayCell(dayNumber, date == today, marks, Modifier.weight(1f))
                        }
                    }
                }
            }
            Legend()
        }
    }
}

@Composable
private fun DayCell(day: Int, isToday: Boolean, marks: Set<CalendarMark>, modifier: Modifier) {
    val color = when {
        CalendarMark.PERIOD in marks -> Color(0xFFE85A8C)
        CalendarMark.OVULATION in marks -> Color(0xFF66BB6A)
        CalendarMark.FERTILE in marks -> Color(0xFFC8E6C9)
        CalendarMark.PREDICTED in marks -> Color(0xFFF6C1D1)
        CalendarMark.PMS in marks -> Color(0xFFFFE0B2)
        else -> Color.Transparent
    }
    Column(modifier = modifier.padding(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = day.toString(),
            modifier = Modifier
                .size(28.dp)
                .background(color, CircleShape)
                .padding(top = 4.dp),
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
            color = if (CalendarMark.PERIOD in marks) Color.White else Color.Unspecified
        )
    }
}

@Composable
private fun Legend() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LegendDot(Color(0xFFE85A8C), "Period")
        LegendDot(Color(0xFFF6C1D1), "Predicted")
        LegendDot(Color(0xFFC8E6C9), "Fertile")
        LegendDot(Color(0xFFFFE0B2), "PMS")
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Spacer(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 11.sp, color = Color.Gray)
    }
}

@Composable
fun CycleInsightCard(insight: CycleInsight, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Cycle insights", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(insight.summary, fontSize = 14.sp)
                val variation = insight.variation
                if (variation.shortest != null && variation.longest != null) {
                    Text(
                        "Recent gaps: ${variation.shortest}–${variation.longest} days.",
                        fontSize = 13.sp,
                        color = Color.Gray
                    )
                }
                if (insight.phaseMoods.isNotEmpty()) {
                    Text("Moods logged by estimated phase", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    insight.phaseMoods.forEach { row ->
                        Text(
                            "${row.phase.getDisplayName()}: ${row.mood.displayName} (${row.count})",
                            fontSize = 13.sp
                        )
                    }
                }
                if (insight.frequentSymptoms.isNotEmpty()) {
                    Text("Most logged symptoms", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        insight.frequentSymptoms.joinToString { "${it.first} ×${it.second}" },
                        fontSize = 13.sp
                    )
                }
                if (insight.pmsSymptoms.isNotEmpty()) {
                    Text("Logged in the estimated PMS window", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(insight.pmsSymptoms.joinToString { it.first }, fontSize = 13.sp)
                }
            }
        }
        RecordChartsCard(insight.records)
    }
}

@Composable
fun CycleEducationCard(modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Learn", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            EducationLine(
                "A cycle is counted from one period start to the next. Bleeding is only the first part."
            )
            EducationLine(
                "The fertile window here is the five days before an estimated ovulation day, plus that day. A calendar cannot confirm ovulation."
            )
            EducationLine(
                "PMS days are the week before the estimated next period. Not everyone has symptoms then."
            )
            EducationLine(
                "Irregular gaps are common. See a clinician if bleeding is very heavy, periods stop for months, or pain stops you from daily life. This app does not diagnose."
            )
        }
    }
}

@Composable
private fun EducationLine(text: String) {
    Text(text, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
fun RecordChartsCard(charts: CycleRecordCharts, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("From saved records", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                "Bars count only what was logged. They are not predictions.",
                fontSize = 13.sp,
                color = Color.Gray
            )
            charts.statements.forEach { line ->
                Text(line, fontSize = 14.sp)
            }
            if (charts.cycleLengths.isEmpty()) {
                Text(
                    "Cycle length appears after two period starts, 10 to 90 days apart.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            } else {
                LengthBars(
                    title = "Cycle length",
                    caption = "Days from one period start to the next",
                    rows = charts.cycleLengths
                )
            }
            if (charts.periodLengths.isEmpty()) {
                Text(
                    "Period length appears after a period has an end date.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            } else {
                LengthBars(
                    title = "Period length",
                    caption = "Completed periods with an end date",
                    rows = charts.periodLengths
                )
            }
            if (charts.symptomCounts.isEmpty()) {
                Text(
                    "Symptom counts appear after a symptom is logged.",
                    fontSize = 13.sp,
                    color = Color.Gray
                )
            } else {
                CountBars(charts.symptomCounts)
            }
        }
    }
}

@Composable
private fun LengthBars(title: String, caption: String, rows: List<DatedLength>) {
    val maxDays = rows.maxOf { it.days }.coerceAtLeast(1)
    val formatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(caption, fontSize = 12.sp, color = Color.Gray)
        rows.forEach { row ->
            MetricBar(
                label = row.start.format(formatter),
                value = "${row.days}d",
                fraction = row.days / maxDays.toFloat()
            )
        }
    }
}

@Composable
private fun CountBars(rows: List<SymptomCount>) {
    val maxCount = rows.maxOf { it.count }.coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Symptom counts", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text("Each saved symptom log", fontSize = 12.sp, color = Color.Gray)
        rows.forEach { row ->
            MetricBar(
                label = row.label,
                value = row.count.toString(),
                fraction = row.count / maxCount.toFloat()
            )
        }
    }
}

@Composable
private fun MetricBar(label: String, value: String, fraction: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}
