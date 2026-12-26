package com.example.myloveapp.services

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.workers.NotificationWorker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class CycleReminderWorkTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val profile = CycleProfileRepository(context)
    private var savedEnabled = false
    private lateinit var scheduler: CycleCareScheduler

    @Before
    fun setUp() {
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        scheduler = CycleCareScheduler(context)
        savedEnabled = profile.getProfile().remindersEnabled
    }

    @After
    fun tearDown() {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(CYCLE_LOG_REMINDER)
        workManager.cancelUniqueWork(CYCLE_PERIOD_REMINDER)
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.cancel(CYCLE_LOG_NOTIFICATION_ID)
        manager.cancel(CYCLE_PERIOD_NOTIFICATION_ID)
        profile.setReminders(savedEnabled, profile.getProfile().discreetReminders)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            revokeNotifications()
        }
    }

    @Test
    fun permissionDeniedSchedulesNothingAndDoesNotCrash() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            revokeNotifications()
            assertFalse(scheduler.notificationsAllowed())
        }
        scheduler.reschedule(
            enabled = true,
            discreet = true,
            nextPeriod = LocalDate.parse("2026-04-10"),
            inPmsWindow = false,
            now = ZonedDateTime.of(2026, 4, 1, 8, 0, 0, 0, ZoneId.of("Asia/Kolkata")),
            notificationsAllowed = false
        )
        assertEquals(0, awaitCount(CYCLE_LOG_REMINDER, 0))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
        profile.setReminders(false, true)
        val worker = androidx.work.testing.TestListenableWorkerBuilder<NotificationWorker>(context)
            .setInputData(
                workDataOf(
                    "title" to "Cycle estimate",
                    "message" to "Your estimated period is tomorrow. Timing can vary.",
                    "preference_id" to CYCLE_PERIOD_REMINDER,
                    CYCLE_REMINDER_ELAPSED_KEY to 1L
                )
            )
            .build()
        assertEquals(androidx.work.ListenableWorker.Result.success(), worker.doWork())
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun replacingAReminderDoesNotLeaveADuplicate() {
        val now = ZonedDateTime.of(2026, 4, 1, 8, 0, 0, 0, ZoneId.of("Asia/Kolkata"))
        val next = LocalDate.parse("2026-04-10")
        scheduler.reschedule(true, true, next, false, now, notificationsAllowed = true)
        scheduler.reschedule(true, false, next.plusDays(2), true, now, notificationsAllowed = true)
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
        assertEquals(1, awaitCount(CYCLE_PERIOD_REMINDER, 1))
        assertTrue(activeNow(CYCLE_PERIOD_REMINDER).single().tags.contains(CYCLE_PERIOD_REMINDER))
        scheduler.reschedule(false, true, next, false, now, notificationsAllowed = true)
        assertEquals(0, awaitCount(CYCLE_LOG_REMINDER, 0))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun followingLogReminderIsQueuedOnce() {
        profile.setReminders(true, true)
        scheduler.scheduleFollowingLogReminder(notificationsAllowed = true)
        scheduler.scheduleFollowingLogReminder(notificationsAllowed = true)
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun clockMovedPastThePeriodReminderCancelsThatWork() {
        val zone = ZoneId.of("Asia/Kolkata")
        val morning = ZonedDateTime.of(2026, 4, 9, 8, 0, 0, 0, zone)
        scheduler.reschedule(
            true,
            true,
            LocalDate.parse("2026-04-10"),
            false,
            morning,
            notificationsAllowed = true
        )
        assertEquals(1, awaitCount(CYCLE_PERIOD_REMINDER, 1))
        val afterMorning = ZonedDateTime.of(2026, 4, 9, 10, 0, 0, 0, zone)
        scheduler.reschedule(
            true,
            true,
            LocalDate.parse("2026-04-10"),
            false,
            afterMorning,
            notificationsAllowed = true
        )
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
    }

    @Test
    fun rebootStyleRefreshRespectsTheStoredSwitch() {
        profile.setReminders(false, true)
        scheduler.refreshFromStoredRecords()
        assertEquals(0, awaitCount(CYCLE_LOG_REMINDER, 0))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun grantedPermissionCanShowAPrivateCycleReminder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
        if (!scheduler.notificationsAllowed()) {
            throw AssertionError("Notification permission was not granted on this emulator")
        }
        profile.setReminders(true, false)
        NotificationService(context).showCycleCareNotification(
            "Cycle log",
            "A short log today keeps your cycle history useful.",
            CYCLE_LOG_NOTIFICATION_ID
        )
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = checkNotNull(manager.getNotificationChannel(CYCLE_REMINDER_CHANNEL_ID))
            assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
            // API 35 keeps the default as VISIBILITY_NO_OVERRIDE (-1000). Apps cannot force a
            // channel override; the notification visibility and public version do that.
            val channelVisibility = channel.lockscreenVisibility
            assertTrue(
                "channel lock-screen visibility was $channelVisibility",
                channelVisibility == Notification.VISIBILITY_PRIVATE || channelVisibility == -1000
            )
        }
        val posted = manager.activeNotifications.firstOrNull { it.id == CYCLE_LOG_NOTIFICATION_ID }
        assertNotNull(posted)
        val notification = posted!!.notification
        assertTrue(
            "notification visibility was ${notification.visibility}",
            notification.visibility == Notification.VISIBILITY_PRIVATE || notification.visibility == -1000
        )
        assertNotNull(notification.contentIntent)
        assertEquals(
            "Cycle log",
            notification.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        )
        val publicVersion = checkNotNull(notification.publicVersion)
        val lockScreen = "${publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE)} ${
            publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT)
        }".lowercase()
        listOf("period", "cycle", "pms", "bleed", "ovulation").forEach { word ->
            assertFalse(lockScreen, lockScreen.contains(word))
        }
        manager.cancel(CYCLE_LOG_NOTIFICATION_ID)
    }

    @Test
    fun manifestReceivesBootTimezoneAndClockChanges() {
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val permissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(permissions.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertTrue(permissions.contains(Manifest.permission.RECEIVE_BOOT_COMPLETED))
        val receiver = context.packageManager.getReceiverInfo(
            ComponentName(context, CycleReminderReceiver::class.java),
            PackageManager.GET_META_DATA
        )
        assertTrue(receiver.enabled)
        assertFalse(receiver.exported)
        val dump = shell("dumpsys package ${context.packageName}")
        assertTrue(dump.contains(CycleReminderReceiver::class.java.name))
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        ).forEach { action ->
            assertTrue(action, dump.contains(action))
        }
    }

    private fun awaitCount(name: String, expected: Int): Int {
        val deadline = System.currentTimeMillis() + TimeUnit.SECONDS.toMillis(5)
        var count = activeNow(name).size
        while (System.currentTimeMillis() < deadline && count != expected) {
            Thread.sleep(40)
            count = activeNow(name).size
        }
        return count
    }

    private fun activeNow(name: String): List<WorkInfo> {
        return WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().filter {
            it.state == WorkInfo.State.ENQUEUED ||
                it.state == WorkInfo.State.BLOCKED ||
                it.state == WorkInfo.State.RUNNING
        }
    }

    private fun revokeNotifications() {
        shell("pm revoke ${context.packageName} ${Manifest.permission.POST_NOTIFICATIONS}")
    }

    private fun shell(command: String): String {
        val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return output.use { descriptor ->
            java.io.FileInputStream(descriptor.fileDescriptor).bufferedReader().readText()
        }
    }
}
