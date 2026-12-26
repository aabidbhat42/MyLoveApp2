package com.example.myloveapp.data.database

import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteException
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Builds a database from the exported version 6 schema, then opens it with the
 * current version 7 Room configuration. This is not a version 7 file with the
 * version number edited.
 */
@RunWith(AndroidJUnit4::class)
class CycleMigrationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        CycleDatabase::class.java
    )

    @Test
    fun version6FixtureMigratesWithoutLosingRecords() {
        val name = "cycle-v6-migration.db"
        val created = helper.createDatabase(name, 6)
        insertVersion6Fixture(created)
        assertEquals(6, created.version)
        assertFalse(columnNames(created, "symptoms").contains("customLabel"))
        created.close()

        val migrated = helper.runMigrationsAndValidate(
            name,
            7,
            true,
            CycleDatabase.MIGRATION_6_7
        )
        assertEquals(7, migrated.version)
        assertTrue(columnNames(migrated, "symptoms").contains("customLabel"))
        assertEquals(0, columnNotNull(migrated, "symptoms", "customLabel"))
        migrated.close()

        val database = openVersion7(name)
        runBlocking {
            val cycles = database.cycleDao().getAllCyclesList().associateBy { it.id }
            assertEquals(setOf(COMPLETED_ID, SECOND_ID, ONGOING_ID), cycles.keys)
            assertEquals(JAN_1, cycles.getValue(COMPLETED_ID).startDate)
            assertEquals(JAN_5, cycles.getValue(COMPLETED_ID).endDate)
            assertEquals(28, cycles.getValue(COMPLETED_ID).avgLength)
            assertEquals(2, cycles.getValue(COMPLETED_ID).flowLevel)
            assertEquals("[\"cramps\"]", cycles.getValue(COMPLETED_ID).legacySymptomsJson)
            assertEquals("low", cycles.getValue(COMPLETED_ID).legacyMood)
            assertEquals("imported from the old tracker", cycles.getValue(COMPLETED_ID).legacyNotes)
            assertEquals("2024-01-01T00:00:00Z", cycles.getValue(COMPLETED_ID).legacyCreatedAtIso)
            assertEquals(7, cycles.getValue(COMPLETED_ID).legacyMenstrualId)
            assertEquals(JAN_29, cycles.getValue(SECOND_ID).startDate)
            assertEquals(FEB_3, cycles.getValue(SECOND_ID).endDate)
            assertNull(cycles.getValue(SECOND_ID).legacyMenstrualId)
            assertEquals(FEB_26, cycles.getValue(ONGOING_ID).startDate)
            assertNull(cycles.getValue(ONGOING_ID).endDate)
            assertEquals(ONGOING_ID, database.cycleDao().getCurrentCycle()?.id)

            val moods = database.moodDao().getAllMoodsForTraining().associateBy { it.id }
            assertEquals(setOf(21L, 22L, 23L), moods.keys)
            assertEquals(COMPLETED_ID, moods.getValue(21L).cycleId)
            assertEquals(JAN_1, moods.getValue(21L).date)
            assertEquals(MoodType.HAPPY, moods.getValue(21L).moodType)
            assertEquals("first morning", moods.getValue(21L).notes)
            assertEquals(7.5f, moods.getValue(21L).sleepHours)
            assertEquals(2, moods.getValue(21L).stressLevel)
            assertEquals(SECOND_ID, moods.getValue(22L).cycleId)
            assertEquals(MoodType.ANXIOUS, moods.getValue(22L).moodType)
            assertEquals("", moods.getValue(22L).notes)
            assertNull(moods.getValue(22L).sleepHours)
            assertNull(moods.getValue(22L).stressLevel)
            assertEquals(ONGOING_ID, moods.getValue(23L).cycleId)
            assertEquals(FEB_27, moods.getValue(23L).date)
            assertEquals(MoodType.TIRED, moods.getValue(23L).moodType)

            val symptoms = database.symptomDao().getAllSymptomsForBackup().associateBy { it.id }
            assertEquals(setOf(101L, 102L, 103L, 104L, 105L), symptoms.keys)
            assertEquals(SymptomType.CRAMPS, symptoms.getValue(101L).symptomType)
            assertEquals(JAN_1, symptoms.getValue(101L).date)
            assertEquals(3, symptoms.getValue(101L).intensity)
            assertEquals(COMPLETED_ID, symptoms.getValue(101L).cycleId)
            assertEquals(SymptomType.HEADACHE, symptoms.getValue(102L).symptomType)
            assertEquals(JAN_2, symptoms.getValue(102L).date)
            assertEquals(SymptomType.BLOATING, symptoms.getValue(103L).symptomType)
            assertEquals(SECOND_ID, symptoms.getValue(103L).cycleId)
            assertEquals(SymptomType.FATIGUE, symptoms.getValue(104L).symptomType)
            assertEquals(FEB_26, symptoms.getValue(104L).date)
            assertEquals(SymptomType.OTHER, symptoms.getValue(105L).symptomType)
            assertEquals(FEB_27, symptoms.getValue(105L).date)
            assertEquals(1, symptoms.getValue(105L).intensity)
            symptoms.values.forEach { symptom ->
                assertNull(symptom.customLabel)
            }

            val sleep = database.sleepDao().getAllSleepEntriesList().single()
            assertEquals(31L, sleep.id)
            assertEquals(JAN_1, sleep.date)
            assertEquals(4, sleep.quality)
            assertEquals("kept.jpg", database.photoDao().getAllPhotosList().single().fileName)
            assertEquals("Anniversary", database.specialDateDao().getAllDatesList().single().title)

            val customId = database.symptomDao().insertSymptom(
                Symptom(
                    cycleId = ONGOING_ID,
                    date = FEB_27,
                    symptomType = SymptomType.OTHER,
                    intensity = 2,
                    customLabel = "jaw pain"
                )
            )
            val unlabeledId = database.symptomDao().insertSymptom(
                Symptom(
                    cycleId = ONGOING_ID,
                    date = FEB_27,
                    symptomType = SymptomType.ACNE,
                    intensity = 1,
                    customLabel = null
                )
            )
            assertFalse(customId in symptoms.keys)
            assertFalse(unlabeledId in symptoms.keys)
            val saved = database.symptomDao().getAllSymptomsForBackup().associateBy { it.id }
            assertEquals("jaw pain", saved.getValue(customId).customLabel)
            assertEquals(SymptomType.OTHER, saved.getValue(customId).symptomType)
            assertNull(saved.getValue(unlabeledId).customLabel)
            assertEquals(SymptomType.ACNE, saved.getValue(unlabeledId).symptomType)
            assertEquals(7, saved.size)

            // A period that still has mood or symptom rows is not removed.
            assertEquals(0, database.cycleDao().deleteCycle(SECOND_ID))
            assertEquals(SECOND_ID, database.cycleDao().getCycleById(SECOND_ID)?.id)
            assertTrue(database.moodDao().getAllMoodsForTraining().any { it.id == 22L })
            assertTrue(database.symptomDao().getAllSymptomsForBackup().any { it.id == 103L })

            database.cycleDao().deletePeriodAndEntries(SECOND_ID)
            assertNull(database.cycleDao().getCycleById(SECOND_ID))
            val remainingMoods = database.moodDao().getAllMoodsForTraining()
            val remainingSymptoms = database.symptomDao().getAllSymptomsForBackup()
            assertFalse(remainingMoods.any { it.cycleId == SECOND_ID || it.id == 22L })
            assertFalse(remainingSymptoms.any { it.cycleId == SECOND_ID || it.id == 103L })
            assertTrue(remainingMoods.any { it.id == 21L && it.cycleId == COMPLETED_ID })
            assertTrue(remainingSymptoms.any { it.id == 101L && it.cycleId == COMPLETED_ID })
            assertTrue(remainingSymptoms.any { it.id == customId && it.customLabel == "jaw pain" })

            try {
                database.symptomDao().insertSymptom(
                    Symptom(
                        cycleId = 999L,
                        date = FEB_27,
                        symptomType = SymptomType.CRAMPS,
                        intensity = 1
                    )
                )
                fail("A symptom must keep its foreign key to an existing period")
            } catch (error: SQLiteConstraintException) {
                assertTrue(error.message.orEmpty(), error.message.orEmpty().contains("FOREIGN KEY"))
            }
        }
    }

    @Test
    fun missingMigrationLeavesTheVersion6RowsInPlace() {
        val name = "cycle-v6-no-migration.db"
        val created = helper.createDatabase(name, 6)
        insertVersion6Fixture(created)
        created.close()

        val withoutMigration = Room.databaseBuilder(context, CycleDatabase::class.java, name).build()
        try {
            withoutMigration.openHelper.writableDatabase
            fail("Room opened a version 6 database without the migration")
        } catch (error: IllegalStateException) {
            assertTrue(
                error.message.orEmpty(),
                error.message.orEmpty().contains("A migration from 6 to 7 was required")
            )
        } finally {
            withoutMigration.close()
        }

        val migrated = helper.runMigrationsAndValidate(
            name,
            7,
            true,
            CycleDatabase.MIGRATION_6_7
        )
        assertEquals(5, countRows(migrated, "symptoms"))
        assertEquals(3, countRows(migrated, "cycles"))
        assertEquals(3, countRows(migrated, "moods"))
        migrated.close()
    }

    @Test
    fun addingTheCustomLabelColumnTwiceFailsWithoutDeletingRows() {
        val name = "cycle-v6-repeat-migration.db"
        val created = helper.createDatabase(name, 6)
        insertVersion6Fixture(created)
        CycleDatabase.MIGRATION_6_7.migrate(created)
        try {
            CycleDatabase.MIGRATION_6_7.migrate(created)
            fail("Running the column add twice should fail")
        } catch (error: SQLiteException) {
            assertTrue(error.message.orEmpty(), error.message.orEmpty().contains("duplicate column"))
        }
        assertEquals(6, created.version)
        assertEquals(5, countRows(created, "symptoms"))
        assertEquals(3, countRows(created, "cycles"))
        assertEquals(3, countRows(created, "moods"))
        created.query("SELECT id, symptomType, date, intensity, customLabel FROM symptoms ORDER BY id").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(101L, cursor.getLong(0))
            assertEquals("CRAMPS", cursor.getString(1))
            assertEquals(JAN_1, cursor.getLong(2))
            assertEquals(3, cursor.getInt(3))
            assertTrue(cursor.isNull(4))
        }
        created.close()
    }

    private fun openVersion7(name: String): CycleDatabase {
        val database = Room.databaseBuilder(context, CycleDatabase::class.java, name)
            .addMigrations(
                CycleDatabase.MIGRATION_4_5,
                CycleDatabase.MIGRATION_5_6,
                CycleDatabase.MIGRATION_6_7
            )
            .build()
        helper.closeWhenFinished(database)
        return database
    }

    private fun insertVersion6Fixture(db: SupportSQLiteDatabase) {
        db.execSQL(
            "INSERT INTO cycles (id, startDate, endDate, avgLength, flowLevel, legacySymptomsJson, legacyMood, legacyNotes, legacyCreatedAtIso, legacyMenstrualId) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(COMPLETED_ID, JAN_1, JAN_5, 28, 2, "[\"cramps\"]", "low", "imported from the old tracker", "2024-01-01T00:00:00Z", 7)
        )
        db.execSQL(
            "INSERT INTO cycles (id, startDate, endDate, avgLength, flowLevel, legacySymptomsJson, legacyMood, legacyNotes, legacyCreatedAtIso, legacyMenstrualId) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(SECOND_ID, JAN_29, FEB_3, 29, 1, null, null, null, null, null)
        )
        db.execSQL(
            "INSERT INTO cycles (id, startDate, endDate, avgLength, flowLevel, legacySymptomsJson, legacyMood, legacyNotes, legacyCreatedAtIso, legacyMenstrualId) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(ONGOING_ID, FEB_26, null, 30, 0, null, null, "still open", null, null)
        )
        db.execSQL(
            "INSERT INTO moods (id, cycleId, date, moodType, notes, sleepHours, stressLevel) VALUES (?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(21L, COMPLETED_ID, JAN_1, "HAPPY", "first morning", 7.5, 2)
        )
        db.execSQL(
            "INSERT INTO moods (id, cycleId, date, moodType, notes, sleepHours, stressLevel) VALUES (?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(22L, SECOND_ID, JAN_29, "ANXIOUS", "", null, null)
        )
        db.execSQL(
            "INSERT INTO moods (id, cycleId, date, moodType, notes, sleepHours, stressLevel) VALUES (?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(23L, ONGOING_ID, FEB_27, "TIRED", "long day", 5.0, 4)
        )
        insertSymptom(db, 101L, COMPLETED_ID, JAN_1, "CRAMPS", 3)
        insertSymptom(db, 102L, COMPLETED_ID, JAN_2, "HEADACHE", 2)
        insertSymptom(db, 103L, SECOND_ID, JAN_29, "BLOATING", 4)
        insertSymptom(db, 104L, ONGOING_ID, FEB_26, "FATIGUE", 5)
        insertSymptom(db, 105L, ONGOING_ID, FEB_27, "OTHER", 1)
        db.execSQL(
            "INSERT INTO sleep_entries (id, date, sleepTime, wakeTime, sleepDuration, quality) VALUES (?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(31L, JAN_1, 1704103200000L, 1704132000000L, 28800000L, 4)
        )
        db.execSQL(
            "INSERT INTO photo_memories (id, fileName, caption, dateAdded, dateTaken, location) VALUES (?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(41L, "kept.jpg", "saved", JAN_1, JAN_1, null)
        )
        db.execSQL(
            "INSERT INTO special_dates (id, month, day, title, message, audioUrl, enabled, themeColor) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
            arrayOf<Any?>(51L, 1, 1, "Anniversary", "Still here", null, 1, "#FFD4AF37")
        )
    }

    private fun insertSymptom(
        db: SupportSQLiteDatabase,
        id: Long,
        cycleId: Long,
        date: Long,
        type: String,
        intensity: Int
    ) {
        db.execSQL(
            "INSERT INTO symptoms (id, cycleId, date, symptomType, intensity) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any?>(id, cycleId, date, type, intensity)
        )
    }

    private fun columnNames(db: SupportSQLiteDatabase, table: String): List<String> {
        val names = mutableListOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                names += cursor.getString(nameIndex)
            }
        }
        return names
    }

    private fun columnNotNull(db: SupportSQLiteDatabase, table: String, column: String): Int {
        db.query("PRAGMA table_info(`$table`)").use { cursor ->
            val nameIndex = cursor.getColumnIndex("name")
            val notNullIndex = cursor.getColumnIndex("notnull")
            while (cursor.moveToNext()) {
                if (cursor.getString(nameIndex) == column) {
                    return cursor.getInt(notNullIndex)
                }
            }
        }
        fail("Missing column $table.$column")
        return -1
    }

    private fun countRows(db: SupportSQLiteDatabase, table: String): Int {
        db.query("SELECT COUNT(*) FROM `$table`").use { cursor ->
            assertTrue(cursor.moveToFirst())
            return cursor.getInt(0)
        }
    }

    private companion object {
        const val COMPLETED_ID = 11L
        const val SECOND_ID = 12L
        const val ONGOING_ID = 13L
        const val JAN_1 = 1_704_067_200_000L
        const val JAN_2 = 1_704_153_600_000L
        const val JAN_5 = 1_704_412_800_000L
        const val JAN_29 = 1_706_486_400_000L
        const val FEB_3 = 1_706_918_400_000L
        const val FEB_26 = 1_708_905_600_000L
        const val FEB_27 = 1_708_992_000_000L
    }
}
