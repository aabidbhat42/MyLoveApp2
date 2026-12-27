package com.example.myloveapp.data.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CycleSchemaMigrationTest {
    @Test
    fun customSymptomColumnMigrationOnlyAddsANullableColumn() {
        val sql = SYMPTOM_CUSTOM_LABEL_MIGRATION_SQL
        assertEquals("ALTER TABLE symptoms ADD COLUMN customLabel TEXT", sql)
        assertFalse(sql.contains("DROP", ignoreCase = true))
        assertFalse(sql.contains("DELETE", ignoreCase = true))
    }
}
