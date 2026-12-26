package com.example.myloveapp.ui.cycle

import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import com.example.myloveapp.MainActivity
import com.example.myloveapp.data.database.CycleDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.assertEquals

@RunWith(AndroidJUnit4::class)
class MenstrualWorkflowInstrumentedTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Before
    fun clearMenstrualData() {
        val context = compose.activity
        runBlocking {
            val database = CycleDatabase.getDatabase(context)
            database.moodDao().deleteAllMoods()
            database.symptomDao().deleteAllSymptoms()
            database.cycleDao().deleteAllCycles()
        }
        context.getSharedPreferences("cycle_tracking_profile", 0)
            .edit().clear().commit()
        context.getSharedPreferences("legacy_migration_state", 0)
            .edit().putBoolean("menstrual_db_import_v1_completed", true).commit()
    }

    @Test
    fun setupLogFinishRestartAndDeleteMenstrualRecords() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("Get Started")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Started").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Mood")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Mood").performClick()
        compose.onNodeWithText("Set up tracking").performScrollTo().performClick()

        compose.onNodeWithText("Choose period start date").performClick()
        val today = LocalDate.now()
        // Material3 merges each day into one button whose text is the full date, not the numeral.
        val dayLabel = today.format(DateTimeFormatter.ofPattern("MMMM d,", Locale.US))
        compose.onAllNodes(hasText(dayLabel, substring = true) and hasClickAction())[0].performClick()
        compose.onNodeWithText("Choose date").performClick()

        compose.onNodeWithTag("setup-cycle-length").performTextInput("28")
        compose.onNodeWithTag("setup-period-length").performTextInput("5")
        compose.onNodeWithText("Still ongoing").performClick()
        compose.onNodeWithTag("cycle-setup-save").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Day 1 of cycle")).fetchSemanticsNodes().isNotEmpty()
        }

        compose.onNodeWithText("Log").performClick()
        compose.onNodeWithText("Happy").performClick()
        compose.onNodeWithTag("log-mood-submit").performClick()
        reveal("Cramps", "Log Mood")
        compose.onNodeWithText("Cramps").performClick()
        revealTag("log-symptom-submit", "Log Mood")
        compose.onNodeWithTag("log-symptom-submit").performClick()

        compose.onNodeWithText("Dashboard").performClick()
        compose.onNodeWithText("End Period").performScrollTo().performClick()
        compose.onNodeWithTag("period-end-confirm").performClick()

        compose.onNodeWithText("History").performClick()
        waitForText("Happy", "Recent Moods")
        waitForText("Cramps", "Recent Moods")
        waitForText("Period ended:", "Recent Moods")

        val context = compose.activity
        val todayStamp = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val firstHandle = Room.databaseBuilder(context, CycleDatabase::class.java, "cycle_tracker_database")
            .build()
        val persisted = runBlocking {
            val cycles = firstHandle.cycleDao().getAllCyclesList()
            val moods = firstHandle.moodDao().getAllMoodsForTraining()
            val symptoms = firstHandle.symptomDao().getAllSymptomsForBackup()
            Triple(cycles.single(), moods.single(), symptoms.single())
        }
        firstHandle.close()
        assertEquals(persisted.first.id, persisted.second.cycleId)
        assertEquals(persisted.first.id, persisted.third.cycleId)
        assertEquals(todayStamp, persisted.second.date)
        assertEquals(todayStamp, persisted.third.date)

        val reopened = Room.databaseBuilder(context, CycleDatabase::class.java, "cycle_tracker_database")
            .build()
        runBlocking {
            // A parent period cannot be removed while it still owns history.
            assertEquals(0, reopened.cycleDao().deleteCycle(persisted.first.id))
            assertEquals(1, reopened.moodDao().getAllMoodsForTraining().size)
            assertEquals(1, reopened.symptomDao().getAllSymptomsForBackup().size)
        }
        reopened.close()

        compose.activityRule.scenario.recreate()
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("Get Started")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Started").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Mood")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Mood").performClick()
        compose.onNodeWithText("History").performClick()
        waitForText("Happy", "Recent Moods")
        waitForText("Cramps", "Recent Moods")

        reveal("Delete", "Recent Moods")
        compose.onAllNodes(hasText("Delete"))[0].performClick()
        waitForText("No moods logged yet.", "Recent Symptoms")
        reveal("Delete", "Recent Symptoms")
        compose.onAllNodes(hasText("Delete"))[0].performClick()
        waitForText("No symptoms logged yet.", "Recent Symptoms")

        val finalHandle = Room.databaseBuilder(context, CycleDatabase::class.java, "cycle_tracker_database")
            .build()
        runBlocking {
            assertEquals(1, finalHandle.cycleDao().deleteCycle(persisted.first.id))
            assertEquals(0, finalHandle.moodDao().getAllMoodsForTraining().size)
            assertEquals(0, finalHandle.symptomDao().getAllSymptomsForBackup().size)
        }
        finalHandle.close()
    }

    private fun reveal(text: String, anchor: String) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 8_000) {
            if (compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
            swipeList(anchor)
        }
        println(compose.onRoot().printToString())
        error("Could not bring \"$text\" into view")
    }

    private fun revealTag(tag: String, anchor: String) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 8_000) {
            if (compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()) return
            swipeList(anchor)
        }
        println(compose.onRoot().printToString())
        error("Could not bring $tag into view")
    }

    private fun swipeList(anchor: String) {
        val scrollers = compose.onAllNodes(hasScrollAction() and hasAnyDescendant(hasText(anchor)))
        if (scrollers.fetchSemanticsNodes().isNotEmpty()) {
            scrollers[0].performTouchInput { swipeUp() }
        }
        compose.waitForIdle()
    }

    private fun waitForText(text: String, anchor: String) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 12_000) {
            if (compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
            swipeList(anchor)
        }
        println(compose.onRoot().printToString())
        error("Timed out waiting for \"$text\"")
    }
}
