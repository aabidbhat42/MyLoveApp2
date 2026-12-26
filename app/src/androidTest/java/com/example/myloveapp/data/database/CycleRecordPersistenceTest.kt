package com.example.myloveapp.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.MoodType
import com.example.myloveapp.data.models.Symptom
import com.example.myloveapp.data.models.SymptomType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CycleRecordPersistenceTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun customSymptomAndSpottingSurviveClosingTheDatabase() {
        runBlocking {
            context.deleteDatabase(DATABASE_NAME)
            val first = open()
            val cycleId = first.cycleDao().insertCycle(
                Cycle(startDate = 1_767_225_600_000L, endDate = 1_767_484_800_000L, avgLength = 28)
            )
            first.moodDao().insertMood(
                Mood(cycleId = cycleId, date = 1_767_225_600_000L, moodType = MoodType.ANXIOUS, notes = "kept")
            )
            first.symptomDao().insertSymptom(
                Symptom(
                    cycleId = cycleId,
                    date = 1_767_225_600_000L,
                    symptomType = SymptomType.SPOTTING,
                    intensity = 1
                )
            )
            first.symptomDao().insertSymptom(
                Symptom(
                    cycleId = cycleId,
                    date = 1_767_312_000_000L,
                    symptomType = SymptomType.OTHER,
                    intensity = 2,
                    customLabel = "jaw pain"
                )
            )
            first.close()

            val reopened = open()
            val symptoms = reopened.symptomDao().getAllSymptomsForBackup()
            val custom = symptoms.first { it.symptomType == SymptomType.OTHER }
            assertEquals("jaw pain", custom.customLabel)
            assertEquals(SymptomType.SPOTTING, symptoms.first { it.customLabel == null }.symptomType)
            assertEquals(MoodType.ANXIOUS, reopened.moodDao().getAllMoodsForTraining().single().moodType)
            assertEquals(1, reopened.cycleDao().getAllCyclesList().size)
            reopened.close()
            context.deleteDatabase(DATABASE_NAME)
        }
    }

    private fun open(): CycleDatabase =
        Room.databaseBuilder(context, CycleDatabase::class.java, DATABASE_NAME).build()

    private companion object {
        const val DATABASE_NAME = "cycle_persistence_audit.db"
    }
}
