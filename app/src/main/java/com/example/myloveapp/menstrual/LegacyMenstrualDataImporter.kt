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
        val migrationPreferences = context.getSharedPreferences(
            "legacy_migration_state",
            Context.MODE_PRIVATE
        )
        val importCompletedKey = "menstrual_db_import_v1_completed"
        if (migrationPreferences.getBoolean(importCompletedKey, false)) {
            return Result(imported = 0, skippedInvalidDates = 0, alreadyImported = 0)
        }

        val sourceRecords = MenstrualDatabase.getDatabase(context).menstrualCycleDao().getAllCyclesList()
        // Do not mark an empty source as complete. This allows a later retry if
        // the legacy database is populated after the first app launch.
        if (sourceRecords.isEmpty()) {
            return Result(imported = 0, skippedInvalidDates = 0, alreadyImported = 0)
        }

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
        // Mark only after the target transaction succeeds. This prevents a
        // cleared target database from silently restoring records that the
        // user previously chose to remove. A crash before this write is safe:
        // the unique legacy IDs make the next import attempt idempotent.
        migrationPreferences.edit().putBoolean(importCompletedKey, true).apply()
        return Result(inserted, skipped, alreadyPresent)
    }

    private fun parseDate(value: String): Long? = try {
        LocalDate.parse(value).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (_: Exception) {
        null
    }
}
