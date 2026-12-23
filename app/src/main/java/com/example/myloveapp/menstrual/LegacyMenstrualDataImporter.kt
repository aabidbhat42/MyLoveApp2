package com.example.myloveapp.menstrual

import android.content.Context
import androidx.room.withTransaction
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.data.models.Cycle
import java.time.LocalDate
import java.time.ZoneId

/**
 * Copies records from the former menstrual_db into the canonical cycle database.
 * The source database is deliberately retained; unique legacy IDs make retries safe.
 */
class LegacyMenstrualDataImporter(
    private val context: Context,
    private val target: CycleDatabase
) {
    data class Result(val imported: Int, val skippedInvalidDates: Int, val alreadyImported: Int)

    suspend fun importExistingRecords(): Result {
        val sourceRecords = MenstrualDatabase.getDatabase(context).menstrualCycleDao().getAllCyclesList()
        var inserted = 0
        var skipped = 0
        var alreadyPresent = 0

        target.withTransaction {
            val dao = target.cycleDao()
            sourceRecords.forEach { legacy ->
                val start = parseDate(legacy.startDateIso)
                val end = legacy.endDateIso?.let(::parseDate)
                val hasInvalidEnd = start != null && legacy.endDateIso != null &&
                    (end == null || end < start)
                if (start == null || hasInvalidEnd) {
                    skipped++
                } else {
                    val id = dao.insertImportedCycle(
                        Cycle(
                            startDate = start,
                            endDate = end,
                            flowLevel = legacy.flowLevel.coerceIn(0, 3),
                            legacySymptomsJson = legacy.symptomsJson,
                            legacyMood = legacy.mood,
                            legacyNotes = legacy.notes,
                            legacyCreatedAtIso = legacy.createdAtIso,
                            legacyMenstrualId = legacy.id
                        )
                    )
                    if (id == -1L) alreadyPresent++ else inserted++
                }
            }
        }
        return Result(inserted, skipped, alreadyPresent)
    }

    private fun parseDate(value: String): Long? = try {
        LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (_: Exception) {
        null
    }
}
