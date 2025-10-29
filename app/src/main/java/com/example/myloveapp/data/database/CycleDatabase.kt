package com.example.myloveapp.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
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

/**
 * Room Database for Cycle, Mood, Symptom, Sleep, Photo, and SpecialDate entities
 * 
 * Provides local SQLite storage for all app data
 * All data is stored locally and never uploaded to cloud
 */
@Database(
    entities = [Cycle::class, Mood::class, Symptom::class, SleepEntry::class, PhotoMemory::class, SpecialDate::class],
    version = 4,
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
        @Volatile
        private var INSTANCE: CycleDatabase? = null
        
        private const val DATABASE_NAME = "cycle_tracker_database"
        
        /**
         * Get database instance (singleton pattern)
         */
        fun getDatabase(context: Context): CycleDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    CycleDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration() // For development - removes in production
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

