package com.example.myloveapp.ui.cycle

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.printToString
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import com.example.myloveapp.MainActivity
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.data.models.SymptomType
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
        waitUntilOrDump("Today's date was not selectable in the setup calendar") {
            compose.onAllNodes(hasTodayDate(today) and hasClickAction() and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        val todayNodes = compose.onAllNodes(
            hasTodayDate(today) and hasClickAction() and isEnabled() and hasText("Today", substring = true)
        )
        val dayNodes = if (todayNodes.fetchSemanticsNodes().isNotEmpty()) {
            todayNodes
        } else {
            compose.onAllNodes(hasTodayDate(today) and hasClickAction() and isEnabled())
        }
        dayNodes[dayNodes.fetchSemanticsNodes().lastIndex].performClick()
        compose.onNodeWithText("Choose date").performClick()

        waitUntilOrDump("Start button did not show ${today.dayOfMonth} ${today.year}") {
            compose.onAllNodes(hasText("Period started:", substring = true)).fetchSemanticsNodes().any { node ->
                val text = node.config.getOrNull(SemanticsProperties.Text)
                    .orEmpty()
                    .joinToString(" ") { it.text }
                text.contains(today.year.toString()) &&
                    Regex("(?<!\\d)${today.dayOfMonth}(?!\\d)").containsMatchIn(text)
            }
        }

        compose.onNodeWithTag("setup-cycle-length").performTextInput("28")
        compose.onNodeWithTag("setup-period-length").performTextInput("5")
        compose.onNodeWithText("Still ongoing").performClick()
        waitUntilOrDump("Setup save stayed disabled") {
            compose.onAllNodes(hasTestTag("cycle-setup-save") and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("cycle-setup-save").performClick()
        assertSetupDisplayedCycle()
        waitUntilOrDump("Setup dialog stayed open after the cycle was saved") {
            compose.onAllNodes(hasTestTag("cycle-setup-dialog")).fetchSemanticsNodes().isEmpty()
        }

        compose.onNodeWithText("Log").performClick()
        compose.onNodeWithText("Happy").performClick()
        compose.onNodeWithTag("log-mood-submit").performClick()
        revealTag("symptom-CRAMPS", "cycle-log-list")
        compose.onNodeWithTag("symptom-CRAMPS").performScrollTo().performClick()
        waitUntilOrDump("Cramps chip did not stay selected") {
            compose.onAllNodes(hasTestTag("symptom-CRAMPS") and isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        waitUntilOrDump("Symptom save stayed disabled") {
            seek("cycle-log-list") {
                compose.onAllNodes(hasTestTag("log-symptom-submit") and isEnabled())
                    .fetchSemanticsNodes().isNotEmpty()
            }
        }
        compose.onNodeWithTag("log-symptom-submit").performClick()
        val loggingContext = compose.activity
        val logged = runBlocking {
            val dao = CycleDatabase.getDatabase(loggingContext).symptomDao()
            var rows = dao.getAllSymptomsForBackup()
            val start = System.currentTimeMillis()
            while (rows.none { it.symptomType == SymptomType.CRAMPS } && System.currentTimeMillis() - start < 8_000) {
                Thread.sleep(200)
                rows = dao.getAllSymptomsForBackup()
            }
            rows
        }
        assertEquals(listOf(SymptomType.CRAMPS), logged.map { it.symptomType })

        compose.onNodeWithText("Dashboard").performClick()
        reveal("End Period", "cycle-dashboard-list")
        compose.onNodeWithText("End Period").performClick()
        compose.onNodeWithTag("period-end-confirm").performClick()

        compose.onNodeWithText("History").performClick()
        waitForText("Happy", "cycle-history-list")
        waitForText("Cramps", "cycle-history-list")
        waitForText("Period ended:", "cycle-history-list")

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
        waitForText("Happy", "cycle-history-list")
        waitForText("Cramps", "cycle-history-list")

        revealTag("history-delete-mood", "cycle-history-list")
        compose.onNodeWithTag("history-delete-mood").performClick()
        waitForText("No moods logged yet.", "cycle-history-list")
        revealTag("history-delete-symptom", "cycle-history-list")
        compose.onNodeWithTag("history-delete-symptom").performClick()
        waitForText("No symptoms logged yet.", "cycle-history-list")

        val finalHandle = Room.databaseBuilder(context, CycleDatabase::class.java, "cycle_tracker_database")
            .build()
        runBlocking {
            assertEquals(1, finalHandle.cycleDao().deleteCycle(persisted.first.id))
            assertEquals(0, finalHandle.moodDao().getAllMoodsForTraining().size)
            assertEquals(0, finalHandle.symptomDao().getAllSymptomsForBackup().size)
        }
        finalHandle.close()
    }

    private fun reveal(text: String, listTag: String) {
        if (seek(listTag) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }) {
            return
        }
        println(compose.onRoot().printToString())
        error("Could not bring \"$text\" into view")
    }

    private fun revealTag(tag: String, listTag: String) {
        if (seek(listTag) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }) return
        println(compose.onRoot().printToString())
        error("Could not bring $tag into view")
    }

    private fun waitForText(text: String, listTag: String) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 12_000) {
            if (seek(listTag) { compose.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }) {
                return
            }
            compose.waitForIdle()
        }
        println(compose.onRoot().printToString())
        error("Timed out waiting for \"$text\"")
    }

    private fun seek(listTag: String, found: () -> Boolean): Boolean {
        if (found()) return true
        val list = compose.onAllNodes(hasTestTag(listTag))
        if (list.fetchSemanticsNodes().isEmpty()) return false
        repeat(16) {
            list[0].performTouchInput { swipeUp(startY = bottom * 0.62f, endY = bottom * 0.42f) }
            compose.waitForIdle()
            if (found()) return true
        }
        repeat(12) {
            list[0].performTouchInput { swipeDown(startY = bottom * 0.42f, endY = bottom * 0.62f) }
            compose.waitForIdle()
            if (found()) return true
        }
        return found()
    }

    private fun hasTodayDate(today: LocalDate): SemanticsMatcher {
        val monthName = today.format(DateTimeFormatter.ofPattern("MMMM", Locale.getDefault()))
        val day = today.dayOfMonth.toString()
        val year = today.year.toString()
        return SemanticsMatcher("calendar day $monthName $day $year") { node ->
            val text = node.config.getOrNull(SemanticsProperties.Text)
                .orEmpty()
                .joinToString(" ") { it.text }
            text.contains(monthName) &&
                text.contains(year) &&
                Regex("(?<!\\d)$day(?!\\d)").containsMatchIn(text)
        }
    }

    private fun assertSetupDisplayedCycle() {
        val start = System.currentTimeMillis()
        var labelText = ""
        while (System.currentTimeMillis() - start < 12_000) {
            val errorNodes = compose.onAllNodes(hasTestTag("cycle-setup-error"), useUnmergedTree = true)
                .fetchSemanticsNodes()
            if (errorNodes.isNotEmpty()) {
                val message = errorNodes.joinToString(" ") { nodeText(it) }
                error("Setup save was rejected: $message. ${oneLine(diagnosticDump())}")
            }
            val labels = compose.onAllNodes(hasTestTag("cycle-day-label"), useUnmergedTree = true)
                .fetchSemanticsNodes()
            labelText = labels.joinToString(" ") { nodeText(it) }
            val dayShown = labelText.contains("Day 1 of cycle") ||
                compose.onAllNodes(hasText("Day 1 of cycle"), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            if (dayShown) return
            compose.waitForIdle()
        }
        error(
            "Day 1 of cycle was not shown after setup. label=[$labelText]. ${oneLine(diagnosticDump())}"
        )
    }

    private fun waitUntilOrDump(reason: String, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 10_000) {
            if (condition()) return
            compose.waitForIdle()
        }
        error("$reason. ${oneLine(diagnosticDump())}")
    }

    private fun nodeText(node: androidx.compose.ui.semantics.SemanticsNode): String {
        return node.config.getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .joinToString(" ") { it.text }
    }

    private fun oneLine(value: String): String = value.replace("\n", " | ")

    private fun diagnosticDump(): String {
        val context = compose.activity
        val cycles = runBlocking {
            CycleDatabase.getDatabase(context).cycleDao().getAllCyclesList().joinToString { cycle ->
                "#${cycle.id} start=${cycle.startDate} end=${cycle.endDate}"
            }
        }
        val profile = context.getSharedPreferences("cycle_tracking_profile", 0).all
        val tree = compose.onRoot().printToString()
        val interesting = tree.lineSequence().filter { line ->
            listOf("Day ", "Period", "overlap", "future", "Set up", "Save", "Could not", "Choose", "Text =")
                .any { token -> line.contains(token, ignoreCase = true) }
        }.take(80).joinToString("\n")
        return "cycles=[$cycles]\nprofile=$profile\n$interesting"
    }
}
