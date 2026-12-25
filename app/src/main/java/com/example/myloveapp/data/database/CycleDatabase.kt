package com.example.myloveapp.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import com.example.myloveapp.data.dao.CycleDao
import com.example.myloveapp.data.dao.MoodDao
import com.example.myloveapp.data.dao.SymptomDao
import com.example.myloveapp.data.dao.SleepDao
import com.example.myloveapp.data.dao.PhotoDao
import com.example.myloveapp.data.dao.SpecialDateDao
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SleepEntry
import com.example.myloveapp.data.models.PhotoMemory
import com.example.myloveapp.data.models.SpecialDate

/** Converts v5 device-local calendar timestamps to stable UTC calendar-day stamps. */
internal fun canonicalUtcDayForLegacyTimestamp(timestamp: Long, sourceZone: ZoneId): Long {
    val localDate = Instant.ofEpochMilli(timestamp).atZone(sourceZone).toLocalDate()
    return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}

@Database(
    entities = [Cycle::class, Mood::class, Symptom::class, SleepEntry::class, PhotoMemory::class, SpecialDate::class],
    version = 7,
    exportSchema = false
)
abstract class CycleDatabase : RoomDatabase() {
    abstract fun cycleDao(): CycleDao
    abstract fun moodDao(): MoodDao
    abstract fun symptomDao(): SymptomDao
    abstract fun sleepDao(): SleepDao
    abstract fun photoDao(): PhotoDao
    abstract fun specialDateDao(): SpecialDateDao

    companion object {
        @Volatile private var INSTANCE: CycleDatabase? = null
        private const val DATABASE_NAME = "cycle_tracker_database"

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE cycles ADD COLUMN flowLevel INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE cycles ADD COLUMN legacySymptomsJson TEXT")
                db.execSQL("ALTER TABLE cycles ADD COLUMN legacyMood TEXT")
                db.execSQL("ALTER TABLE cycles ADD COLUMN legacyNotes TEXT")
                db.execSQL("ALTER TABLE cycles ADD COLUMN legacyCreatedAtIso TEXT")
                db.execSQL("ALTER TABLE cycles ADD COLUMN legacyMenstrualId INTEGER")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_cycles_legacyMenstrualId ON cycles(legacyMenstrualId)")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val sourceZone = ZoneId.systemDefault()

                fun migrateDateColumn(table: String, column: String) {
                    val records = mutableListOf<Pair<Long, Long>>()
                    db.query("SELECT id, $column FROM $table WHERE $column IS NOT NULL").use { cursor ->
                        while (cursor.moveToNext()) {
                            records.add(Pair(cursor.getLong(0), cursor.getLong(1)))
                        }
                    }
                    records.forEach { (id, timestamp) ->
                        val utcMidnight = canonicalUtcDayForLegacyTimestamp(timestamp, sourceZone)
                        db.execSQL(
                            "UPDATE $table SET $column = ? WHERE id = ?",
                            arrayOf(utcMidnight, id)
                        )
                    }
                }

                migrateDateColumn("cycles", "startDate")
                migrateDateColumn("cycles", "endDate")
                migrateDateColumn("moods", "date")
                migrateDateColumn("symptoms", "date")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE symptoms ADD COLUMN customLabel TEXT")
            }
        }

        fun getDatabase(context: Context): CycleDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CycleDatabase::class.java,
                    DATABASE_NAME
                ).addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build().also { INSTANCE = it }
            }
    }
}
