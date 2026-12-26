package com.example.myloveapp.services

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.myloveapp.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Launches the real cycle screen from the reminder intent.
 * This is not a tapped shade notification and not a device reboot.
 */
@RunWith(AndroidJUnit4::class)
class CycleReminderIntentTest {
    @Test
    fun reminderIntentOpensTheCycleScreen() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val launch = Intent(context, MainActivity::class.java).apply {
            putExtra(EXTRA_OPEN_CYCLE, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val scenario = ActivityScenario.launch<MainActivity>(launch)
        try {
            scenario.onActivity { activity ->
                assertTrue(activity.intent.getBooleanExtra(EXTRA_OPEN_CYCLE, false))
            }
            val deadline = System.currentTimeMillis() + 30_000
            var found = false
            while (System.currentTimeMillis() < deadline && !found) {
                found = accessibilityHasText("Cycle & Mood Tracker")
                if (!found) Thread.sleep(250)
            }
            assertTrue("cycle screen was not shown", found)
        } finally {
            scenario.close()
        }
    }

    private fun accessibilityHasText(text: String): Boolean {
        val root = InstrumentationRegistry.getInstrumentation().uiAutomation.rootInActiveWindow
            ?: return false
        return try {
            nodeHasText(root, text)
        } finally {
            root.recycle()
        }
    }

    private fun nodeHasText(node: AccessibilityNodeInfo, text: String): Boolean {
        if (node.text?.contains(text) == true) return true
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            val found = try {
                nodeHasText(child, text)
            } finally {
                child.recycle()
            }
            if (found) return true
        }
        return false
    }
}
