package com.example.myloveapp.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CycleReminderManifestTest {
    @Test
    fun manifestRegistersBootTimezoneAndClockChangesWithoutExportingTheReceiver() {
        val manifest = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        ).firstOrNull { it.isFile } ?: error("AndroidManifest.xml was not found from ${File(".").absolutePath}")
        val xml = manifest.readText()
        val receiver = Regex(
            """<receiver\b[^>]*android:name="\.services\.CycleReminderReceiver"[\s\S]*?</receiver>"""
        ).find(xml)?.value ?: error("CycleReminderReceiver is missing from the manifest")
        assertTrue(receiver.contains("""android:enabled="true""""))
        assertTrue(receiver.contains("""android:exported="false""""))
        assertFalse(receiver.contains("""android:exported="true""""))
        listOf(
            "android.intent.action.BOOT_COMPLETED",
            "android.intent.action.TIMEZONE_CHANGED",
            "android.intent.action.TIME_SET"
        ).forEach { action ->
            assertTrue(action, receiver.contains(action))
        }
        assertTrue(xml.contains("android.permission.POST_NOTIFICATIONS"))
        assertTrue(xml.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
    }
}
