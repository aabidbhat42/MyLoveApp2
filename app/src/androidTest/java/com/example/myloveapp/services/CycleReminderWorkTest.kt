package com.example.myloveapp.services

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import java.util.concurrent.Executors
import androidx.work.workDataOf
import com.example.myloveapp.MainActivity
import com.example.myloveapp.repository.CycleProfileRepository
import com.example.myloveapp.workers.NotificationWorker
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class CycleReminderWorkTest {
    @get:Rule
    val testName = TestName()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val profile = CycleProfileRepository(context)
    private var savedEnabled = false
    private var previousCrashHandler: Thread.UncaughtExceptionHandler? = null
    private lateinit var scheduler: CycleCareScheduler

    @Before
    fun setUp() {
        previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            Log.e("CycleReminderStep", "uncaught ${thread.name}: ${error.stackTraceToString()}")
            previousCrashHandler?.uncaughtException(thread, error)
        }
        if (!workManagerReady) {
            val config = Configuration.Builder()
                .setMinimumLoggingLevel(android.util.Log.DEBUG)
                .setExecutor(Executors.newSingleThreadExecutor { runnable ->
                    Thread(runnable, "cycle-reminder-test-wm").apply { isDaemon = true }
                })
                .setInitializationExceptionHandler { error ->
                    Log.e("CycleReminderStep", "workmanager init: ${error.stackTraceToString()}")
                }
                .build()
            // A second test WorkManager opens another connection to the same file and the
            // process can die on the next test with no Java stack.
            WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
            workManagerReady = true
        }
        scheduler = CycleCareScheduler(context)
        savedEnabled = profile.getProfile().remindersEnabled
        step("begin ${testName.methodName}")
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
        // Do not pm-revoke POST_NOTIFICATIONS here. On API 33+ that kills the process
        // ("permissions revoked") and the next test dies with no Java exception.
        Thread.setDefaultUncaughtExceptionHandler(previousCrashHandler)
    }

    @Test
    fun aPermissionDeniedSchedulesNothingAndDoesNotCrash() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Runs before any grant. Revoking a granted POST_NOTIFICATIONS kills the process.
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
    fun manifestDeclaresNotificationPermissions() {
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
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        ).forEach { action ->
            val names = context.packageManager.queryBroadcastReceivers(
                Intent(action).setPackage(context.packageName),
                PackageManager.MATCH_ALL
            ).map { it.activityInfo.name }
            assertTrue("$action -> $names", names.contains(CycleReminderReceiver::class.java.name))
        }
    }

    @Test
    fun bootTimezoneAndClockBroadcastsRescheduleOnce() {
        grantNotifications()
        profile.setReminders(true, true)
        val receiver = CycleReminderReceiver()
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        ).forEach { action ->
            repeat(2) { deliverBroadcast(receiver, action) }
        }
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun broadcastsDoNothingWhenRemindersAreOff() {
        profile.setReminders(false, true)
        val receiver = CycleReminderReceiver()
        deliverBroadcast(receiver, Intent.ACTION_BOOT_COMPLETED)
        deliverBroadcast(receiver, Intent.ACTION_TIMEZONE_CHANGED)
        deliverBroadcast(receiver, Intent.ACTION_TIME_CHANGED)
        assertEquals(0, awaitCount(CYCLE_LOG_REMINDER, 0))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun eachTimeBroadcastClearsAVisibleStaleReminderWithoutSchedulingWork() {
        grantNotifications()
        profile.setReminders(false, true)
        val service = NotificationService(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        val receiver = CycleReminderReceiver()
        listOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED
        ).forEach { action ->
            service.showCycleCareNotification(
                "Cycle estimate",
                "Your estimated period is tomorrow. Timing can vary.",
                CYCLE_PERIOD_NOTIFICATION_ID
            )
            step("$action-posted")
            assertTrue(action, waitForNotification(manager, CYCLE_PERIOD_NOTIFICATION_ID))
            repeat(2) { deliverBroadcast(receiver, action) }
            assertTrue("$action left stale text on screen", waitUntilCleared(manager, CYCLE_PERIOD_NOTIFICATION_ID))
        }
        assertEquals(0, awaitCount(CYCLE_LOG_REMINDER, 0))
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
    }

    @Test
    fun workerDoesNotPostStoredTextWhenThatReminderIsNotDue() {
        profile.setReminders(true, false)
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
        val manager = context.getSystemService(NotificationManager::class.java)
        val stale = manager.activeNotifications.filter { it.id == CYCLE_PERIOD_NOTIFICATION_ID }
        assertTrue(stale.toString(), stale.isEmpty())
    }

    @Test
    fun rescheduleDropsAVisibleReminderThatIsNotDueAndKeepsTheFuturePlan() {
        grantNotifications()
        val service = NotificationService(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        service.showCycleCareNotification(
            "Cycle estimate",
            "Your estimated period is tomorrow. Timing can vary.",
            CYCLE_PERIOD_NOTIFICATION_ID
        )
        assertTrue(waitForNotification(manager, CYCLE_PERIOD_NOTIFICATION_ID))
        val now = ZonedDateTime.of(2026, 4, 8, 8, 0, 0, 0, ZoneId.of("Asia/Kolkata"))
        scheduler.reschedule(
            enabled = true,
            discreet = false,
            nextPeriod = LocalDate.parse("2026-04-10"),
            inPmsWindow = false,
            now = now,
            notificationsAllowed = true
        )
        scheduler.reschedule(
            enabled = true,
            discreet = false,
            nextPeriod = LocalDate.parse("2026-04-10"),
            inPmsWindow = false,
            now = now,
            notificationsAllowed = true
        )
        assertTrue(
            "period reminder stayed visible after it was no longer due: " +
                manager.activeNotifications.filter { it.id == CYCLE_PERIOD_NOTIFICATION_ID }
                    .map { it.notification.extras.getCharSequence(Notification.EXTRA_TITLE) },
            waitUntilCleared(manager, CYCLE_PERIOD_NOTIFICATION_ID)
        )
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
        assertEquals(1, awaitCount(CYCLE_PERIOD_REMINDER, 1))
    }

    @Test
    fun rescheduleRewritesAVisibleDueReminderInsteadOfKeepingOrDuplicatingIt() {
        grantNotifications()
        val service = NotificationService(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        service.showCycleCareNotification(
            "Old title",
            "Stale reminder copy that must not remain.",
            CYCLE_PERIOD_NOTIFICATION_ID
        )
        assertTrue(waitForNotification(manager, CYCLE_PERIOD_NOTIFICATION_ID))
        val now = ZonedDateTime.of(2026, 4, 9, 10, 0, 0, 0, ZoneId.of("Asia/Kolkata"))
        scheduler.reschedule(
            enabled = true,
            discreet = false,
            nextPeriod = LocalDate.parse("2026-04-10"),
            inPmsWindow = false,
            now = now,
            notificationsAllowed = true
        )
        scheduler.reschedule(
            enabled = true,
            discreet = false,
            nextPeriod = LocalDate.parse("2026-04-10"),
            inPmsWindow = false,
            now = now,
            notificationsAllowed = true
        )
        val active = manager.activeNotifications.filter { it.id == CYCLE_PERIOD_NOTIFICATION_ID }
        assertEquals(1, active.size)
        val shown = active.single().notification
        assertEquals("Cycle estimate", shown.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertEquals(
            "Your estimated period is tomorrow. Timing can vary.",
            shown.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        )
        val lockScreen = shown.publicVersion?.let { publicVersion ->
            "${publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE)} ${
                publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT)
            }"
        }.orEmpty().lowercase()
        if (lockScreen.isNotEmpty()) {
            listOf("period", "cycle", "pms", "bleed", "ovulation").forEach { word ->
                assertFalse(lockScreen, lockScreen.contains(word))
            }
        }
        assertEquals(0, awaitCount(CYCLE_PERIOD_REMINDER, 0))
        assertEquals(1, awaitCount(CYCLE_LOG_REMINDER, 1))
    }

    @Test
    fun cycleNotificationUsesPrivateTextAndAnImmutableCycleIntent() {
        grantNotifications()
        val service = NotificationService(context)
        val built = service.buildCycleCareNotification(
            "Cycle log",
            "A short log today keeps your cycle history useful."
        )
        assertEquals(Notification.VISIBILITY_PRIVATE, built.visibility)
        assertEquals("Cycle log", built.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        assertTrue(
            "auto-cancel flag missing from ${built.flags}",
            built.flags and Notification.FLAG_AUTO_CANCEL != 0
        )
        assertTrue(
            "only-alert-once flag missing from ${built.flags}",
            built.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0
        )
        val publicVersion = checkNotNull(built.publicVersion)
        val lockScreen = "${publicVersion.extras.getCharSequence(Notification.EXTRA_TITLE)} ${
            publicVersion.extras.getCharSequence(Notification.EXTRA_TEXT)
        }".lowercase()
        listOf("period", "cycle", "pms", "bleed", "ovulation").forEach { word ->
            assertFalse(lockScreen, lockScreen.contains(word))
        }
        assertNotNull("cycle reminder has no content intent", built.contentIntent)
        val probe = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(EXTRA_OPEN_CYCLE, true)
        }
        val same = PendingIntent.getActivity(
            context,
            CYCLE_REMINDER_CONTENT_REQUEST,
            probe,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        assertNotNull(
            "immutable cycle PendingIntent was not registered for request $CYCLE_REMINDER_CONTENT_REQUEST",
            same
        )
        step("built-ok flags=${built.flags}")

        val manager = context.getSystemService(NotificationManager::class.java)
        step("full-post")
        service.showCycleCareNotification(
            "Cycle log",
            "A short log today keeps your cycle history useful.",
            CYCLE_LOG_NOTIFICATION_ID
        )
        step("full-posted")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = checkNotNull(manager.getNotificationChannel(CYCLE_REMINDER_CHANNEL_ID)) {
                "cycle reminder channel was not created"
            }
            assertEquals(NotificationManager.IMPORTANCE_DEFAULT, channel.importance)
            val channelVisibility = channel.lockscreenVisibility
            assertTrue(
                "channel lock-screen visibility was $channelVisibility",
                channelVisibility == Notification.VISIBILITY_PRIVATE || channelVisibility == -1000
            )
        }
        assertTrue(
            "active ids after full post ${manager.activeNotifications.map { it.id }}",
            waitForNotification(manager, CYCLE_LOG_NOTIFICATION_ID)
        )
        val posted = manager.activeNotifications.first { it.id == CYCLE_LOG_NOTIFICATION_ID }.notification
        assertEquals("Cycle log", posted.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString())
        manager.cancel(CYCLE_LOG_NOTIFICATION_ID)
        assertTrue(
            "still active after cancel ${manager.activeNotifications.map { it.id }}",
            waitUntilCleared(manager, CYCLE_LOG_NOTIFICATION_ID)
        )
        step("cancelled")
    }

    private fun step(name: String) {
        Log.e("CycleReminderStep", name)
    }

    private fun waitForNotification(manager: NotificationManager, id: Int): Boolean {
        val deadline = System.currentTimeMillis() + 3_000
        var ids = manager.activeNotifications.map { it.id }
        while (id !in ids && System.currentTimeMillis() < deadline) {
            Thread.sleep(100)
            ids = manager.activeNotifications.map { it.id }
        }
        step("ids=$ids")
        return id in ids
    }

    private fun waitUntilCleared(manager: NotificationManager, id: Int): Boolean {
        val deadline = System.currentTimeMillis() + 5_000
        while (manager.activeNotifications.any { it.id == id } && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
        }
        return manager.activeNotifications.none { it.id == id }
    }

    private fun grantNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission(
                context.packageName,
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
        assertTrue(
            "notification permission was not visible to the scheduler",
            scheduler.notificationsAllowed()
        )
    }

    private fun deliverBroadcast(receiver: CycleReminderReceiver, action: String) {
        // Not runOnMainSync: onReceive waits for its worker, and blocking the main looper
        // deadlocks anything that posts back to it.
        receiver.onReceive(context, Intent(action))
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

    private companion object {
        @Volatile
        var workManagerReady = false
    }
}
