package com.example.myloveapp.data.database

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class CycleDatabaseDateMigrationTest {
    @Test
    fun legacyCalendarDayIsPreservedWhenTimestampIsCanonicalized() {
        val date = LocalDate.parse("2024-02-29")
        listOf("America/Los_Angeles", "Asia/Kolkata", "Pacific/Auckland").forEach { zoneName ->
            val zone = ZoneId.of(zoneName)
            val legacyLocalMidnight = date.atStartOfDay(zone).toInstant().toEpochMilli()
            assertEquals(
                date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
                canonicalUtcDayForLegacyTimestamp(legacyLocalMidnight, zone)
            )
        }
    }
}
