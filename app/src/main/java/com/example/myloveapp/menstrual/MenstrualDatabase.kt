package com.example.myloveapp.menstrual

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MenstrualCycle::class],
    version = 1,
    exportSchema = false
)
abstract class MenstrualDatabase : RoomDatabase() {
    abstract fun menstrualCycleDao(): MenstrualCycleDao

    companion object {
        @Volatile
        private var INSTANCE: MenstrualDatabase? = null

        fun getDatabase(context: Context): MenstrualDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MenstrualDatabase::class.java,
                    "menstrual_db"
                )
                .fallbackToDestructiveMigration()
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}


