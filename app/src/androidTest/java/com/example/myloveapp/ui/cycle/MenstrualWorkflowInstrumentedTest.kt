package com.example.myloveapp.ui.cycle

import android.util.Log
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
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
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.printToString
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.room.Room
import com.example.myloveapp.MainActivity
import com.example.myloveapp.data.database.CycleDatabase
import com.example.myloveapp.data.models.Cycle
import com.example.myloveapp.data.models.Mood
import com.example.myloveapp.data.models.Symptom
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
        // The setup calendar's enter animation never reaches idle on the emulator when
        // animator scale is left at 1, so the rest of the workflow cannot be checked.
        listOf("animator_duration_scale", "transition_animation_scale", "window_animation_scale").forEach { key ->
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .executeShellCommand("settings put global $key 0")
                .close()
        }
    }

    @Test
    fun setupLogFinishRestartAndDeleteMenstrualRecords() {
        try {
            runWorkflow()
        } catch (error: Throwable) {
            val summary = error.message?.lineSequence()?.firstOrNull()?.take(300)
            Log.e("CycleTest", "workflow failed at step=$lastStep: ${error.javaClass.simpleName}: $summary", error)
            throw AssertionError("workflow failed at step=$lastStep: $summary", error)
        }
    }

    private var lastStep = "start"

    private fun step(name: String) {
        lastStep = name
        Log.i("CycleTest", "step=$name")
    }

    private fun runWorkflow() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasText("Get Started")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Get Started").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText("Mood")).fetchSemanticsNodes().isNotEmpty()
        }
        step("open mood")
        compose.onNodeWithText("Mood").performClick()
        step("open setup")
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
        step("save setup")
        compose.onNodeWithTag("cycle-setup-save").performClick()
        assertSetupDisplayedCycle()
        waitUntilOrDump("Setup dialog stayed open after the cycle was saved") {
            compose.onAllNodes(hasTestTag("cycle-setup-dialog")).fetchSemanticsNodes().isEmpty()
        }
        val todayStamp = LocalDate.now().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val storedSetup = runBlocking {
            CycleDatabase.getDatabase(compose.activity).cycleDao().getAllCyclesList()
        }
        Log.i("CycleTest", "setup rows=${storedSetup.joinToString { "#${it.id} ${it.startDate}->${it.endDate}" }}")
        assertEquals("Setup did not store exactly one period", 1, storedSetup.size)
        assertEquals("Setup did not store today's period start", todayStamp, storedSetup.single().startDate)
        assertEquals("An ongoing period must not have an end date yet", null, storedSetup.single().endDate)
        val setupPrefs = compose.activity.getSharedPreferences("cycle_tracking_profile", 0)
        assertEquals(true, setupPrefs.getBoolean("setup_complete", false))
        assertEquals(28, setupPrefs.getInt("typical_cycle_length", -1))
        assertEquals(5, setupPrefs.getInt("typical_bleeding_days", -1))

        step("log mood")
        compose.onNodeWithText("Log").performClick()
        tapInList("cycle-log-list", hasTestTag("mood-HAPPY"))
        waitUntilOrDump("Happy chip did not stay selected") {
            compose.onAllNodes(hasTestTag("mood-HAPPY") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        tapEnabledInList("cycle-log-list", "log-mood-submit")
        step("log cramps")
        tapInList("cycle-log-list", hasTestTag("symptom-CRAMPS"))
        waitUntilOrDump("Cramps chip did not stay selected") {
            compose.onAllNodes(hasTestTag("symptom-CRAMPS") and isSelected())
                .fetchSemanticsNodes().isNotEmpty()
        }
        tapEnabledInList("cycle-log-list", "log-symptom-submit")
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

        step("end period")
        compose.onNodeWithText("Dashboard").performClick()
        tapInList("cycle-dashboard-list", hasText("End Period"))
        compose.onNodeWithTag("period-end-confirm").performClick()

        step("history before reopen")
        compose.onNodeWithText("History").performClick()
        waitForText("Happy", "cycle-history-list")
        waitForText("Cramps", "cycle-history-list")
        waitForText("Period ended:", "cycle-history-list")

        val context = compose.activity
        // A second Room connection on the live file breaks invalidation when it is closed
        // and stops the activity from being destroyed while it stays open. Read the live
        // database, then reopen a copied file.
        step("reopen database")
        val persisted = runBlocking {
            val database = CycleDatabase.getDatabase(context)
            val cycle = database.cycleDao().getAllCyclesList().single()
            val mood = database.moodDao().getAllMoodsForTraining().single()
            val symptom = database.symptomDao().getAllSymptomsForBackup().single()
            val blockedDelete = database.cycleDao().deleteCycle(cycle.id)
            StoredRecords(cycle, mood, symptom, blockedDelete)
        }
        Log.i(
            "CycleTest",
            "live cycle=#${persisted.cycle.id} mood=#${persisted.mood.id} symptom=#${persisted.symptom.id} blocked=${persisted.blockedDelete}"
        )
        assertEquals(persisted.cycle.id, persisted.mood.cycleId)
        assertEquals(persisted.cycle.id, persisted.symptom.cycleId)
        assertEquals(todayStamp, persisted.mood.date)
        assertEquals(todayStamp, persisted.symptom.date)
        assertEquals(0, persisted.blockedDelete)
        val reopened = openDatabaseCopy(context)
        try {
            val copied = runBlocking {
                StoredRecords(
                    reopened.cycleDao().getAllCyclesList().single(),
                    reopened.moodDao().getAllMoodsForTraining().single(),
                    reopened.symptomDao().getAllSymptomsForBackup().single(),
                    reopened.cycleDao().deleteCycle(persisted.cycle.id)
                )
            }
            assertEquals(persisted.cycle.id, copied.cycle.id)
            assertEquals(persisted.mood.id, copied.mood.id)
            assertEquals(persisted.symptom.id, copied.symptom.id)
            assertEquals(todayStamp, copied.mood.date)
            assertEquals(todayStamp, copied.symptom.date)
            assertEquals(0, copied.blockedDelete)
        } finally {
            reopened.close()
        }

        step("recreate")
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

        step("delete mood")
        tapInList("cycle-history-list", hasTestTag("history-delete-mood"))
        waitForText("No moods logged yet.", "cycle-history-list")
        step("delete symptom")
        tapInList("cycle-history-list", hasTestTag("history-delete-symptom"))
        waitForText("No symptoms logged yet.", "cycle-history-list")

        step("delete period")
        val finalDatabase = CycleDatabase.getDatabase(compose.activity)
        runBlocking {
            assertEquals(0, finalDatabase.moodDao().getAllMoodsForTraining().size)
            assertEquals(0, finalDatabase.symptomDao().getAllSymptomsForBackup().size)
            assertEquals(1, finalDatabase.cycleDao().deleteCycle(persisted.cycle.id))
        }
    }

    private fun tapInList(listTag: String, matcher: SemanticsMatcher) {
        scrollListUntil(listTag, matcher, "Could not bring ${matcher.description} on screen")
        compose.onNode(matcher).performScrollTo().assertIsDisplayed().performClick()
    }

    private fun tapEnabledInList(listTag: String, tag: String) {
        val matcher = hasTestTag(tag) and isEnabled()
        scrollListUntil(listTag, matcher, "$tag stayed disabled")
        compose.onNode(matcher).performScrollTo().assertIsDisplayed().performClick()
    }

    private fun scrollListUntil(
        listTag: String,
        matcher: SemanticsMatcher,
        reason: String,
        timeoutMs: Long = 8_000
    ) {
        val start = System.currentTimeMillis()
        var last = "list was not ready"
        while (System.currentTimeMillis() - start < timeoutMs) {
            try {
                compose.onNodeWithTag(listTag).performScrollToNode(matcher)
                return
            } catch (error: AssertionError) {
                last = error.message.orEmpty().substringBefore("Semantics of the node").take(240)
                Thread.sleep(150)
            }
        }
        fail("$reason. $last")
    }

    private fun waitForText(text: String, listTag: String) {
        val matcher = hasText(text, substring = true)
        val start = System.currentTimeMillis()
        var last = "text was not composed"
        while (System.currentTimeMillis() - start < 12_000) {
            if (compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) {
                return
            }
            try {
                compose.onNodeWithTag(listTag).performScrollToNode(matcher)
                return
            } catch (error: AssertionError) {
                last = error.message.orEmpty().substringBefore("Semantics of the node").take(240)
            }
            Thread.sleep(150)
        }
        fail("Timed out waiting for \"$text\". $last")
    }

    private data class StoredRecords(
        val cycle: Cycle,
        val mood: Mood,
        val symptom: Symptom,
        val blockedDelete: Int
    )

    private fun openDatabaseCopy(context: android.content.Context): CycleDatabase {
        val source = context.getDatabasePath("cycle_tracker_database")
        val snapshotName = "cycle_tracker_reopen_check"
        context.deleteDatabase(snapshotName)
        val target = context.getDatabasePath(snapshotName)
        target.parentFile?.mkdirs()
        source.copyTo(target, overwrite = true)
        java.io.File(source.path + "-wal").takeIf { it.exists() }?.copyTo(
            java.io.File(target.path + "-wal"),
            overwrite = true
        )
        java.io.File(source.path + "-shm").takeIf { it.exists() }?.copyTo(
            java.io.File(target.path + "-shm"),
            overwrite = true
        )
        return Room.databaseBuilder(context, CycleDatabase::class.java, snapshotName).build()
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
                fail("Setup save was rejected: $message")
            }
            val labels = compose.onAllNodes(hasTestTag("cycle-day-label"), useUnmergedTree = true)
                .fetchSemanticsNodes()
            labelText = labels.joinToString(" ") { nodeText(it) }
            val dayShown = labelText.contains("Day 1 of cycle") ||
                compose.onAllNodes(hasText("Day 1 of cycle"), useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            if (dayShown) {
                Log.i("CycleTest", "setup displayed day label=[$labelText]")
                return
            }
            Thread.sleep(150)
        }
        fail("Day 1 of cycle was not shown after setup. label=[$labelText]")
    }

    private fun waitUntilOrDump(reason: String, condition: () -> Boolean) {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 10_000) {
            if (condition()) return
            Thread.sleep(150)
        }
        fail(reason)
    }

    private fun fail(message: String): Nothing {
        val dump = diagnosticDump()
        Log.e("CycleTest", "$message\n$dump")
        val brief = dump.lineSequence().take(12).joinToString(" | ")
        error("$message. $brief")
    }

    private fun nodeText(node: androidx.compose.ui.semantics.SemanticsNode): String {
        return node.config.getOrNull(SemanticsProperties.Text)
            .orEmpty()
            .joinToString(" ") { it.text }
    }

    private fun diagnosticDump(): String {
        val context = compose.activity
        val database = CycleDatabase.getDatabase(context)
        val cycles = runBlocking {
            database.cycleDao().getAllCyclesList().joinToString { cycle ->
                "#${cycle.id} start=${cycle.startDate} end=${cycle.endDate}"
            }
        }
        val moods = runBlocking {
            database.moodDao().getAllMoodsForTraining().joinToString { "#${it.id}:${it.moodType}" }
        }
        val symptoms = runBlocking {
            database.symptomDao().getAllSymptomsForBackup().joinToString { "#${it.id}:${it.symptomType}" }
        }
        val profile = context.getSharedPreferences("cycle_tracking_profile", 0).all
        val tree = compose.onRoot().printToString()
        val interesting = tree.lineSequence().filter { line ->
            listOf("Day ", "Period", "overlap", "future", "Set up", "Save", "Could not", "Choose", "Delete", "No moods", "No symptoms")
                .any { token -> line.contains(token, ignoreCase = true) }
        }.take(40).joinToString("\n")
        return "cycles=[$cycles]\nmoods=[$moods]\nsymptoms=[$symptoms]\nprofile=$profile\n$interesting"
    }
}
