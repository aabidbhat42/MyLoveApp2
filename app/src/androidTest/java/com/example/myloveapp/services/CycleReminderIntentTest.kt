package com.example.myloveapp.services

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myloveapp.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks the cycle screen opened by the reminder extra.
 * The headless emulator does not deliver a real notification tap or reboot.
 */
@RunWith(AndroidJUnit4::class)
class CycleReminderIntentTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun openCycleExtraShowsTheCycleScreen() {
        val activity = compose.activity
        activity.getSharedPreferences("legacy_migration_state", 0)
            .edit()
            .putBoolean("menstrual_db_import_v1_completed", true)
            .commit()
        val updated = Intent(activity.intent).putExtra(EXTRA_OPEN_CYCLE, true)
        compose.runOnUiThread {
            activity.setIntent(updated)
            activity.recreate()
        }
        try {
            compose.waitUntil(timeoutMillis = 20_000) {
                compose.onAllNodesWithText("Cycle & Mood Tracker").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (error: Throwable) {
            val tree = compose.onRoot().printToString().lineSequence().take(40).joinToString("\n")
            throw AssertionError("cycle screen was not shown\n$tree", error)
        }
        compose.onNodeWithText("Cycle & Mood Tracker").assertIsDisplayed()
        assertTrue(compose.activity.intent.getBooleanExtra(EXTRA_OPEN_CYCLE, false))
    }
}
