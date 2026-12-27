package com.example.myloveapp.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** Recomputes reminders after boot, a clock change, or a time-zone change. */
class CycleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val appContext = context.applicationContext
        val work = Thread {
            try {
                CycleCareScheduler(appContext).refreshFromStoredRecords()
            } catch (error: Throwable) {
                // A failed recompute must not crash the process. Opening the app schedules again.
                Log.e(TAG, "Cycle reminder refresh failed", error)
            } finally {
                // goAsync() is null when the receiver is invoked outside a real broadcast.
                pending?.finish()
            }
        }
        work.start()
        if (pending == null) {
            // Direct calls have no PendingResult. Wait on this thread so the refresh finishes
            // before the caller continues. Do not block the main looper: WorkManager and Room
            // can post back to it.
            work.join(REFRESH_JOIN_MS)
            if (work.isAlive) {
                Log.e(TAG, "Cycle reminder refresh did not finish within ${REFRESH_JOIN_MS}ms")
            }
        }
    }

    private companion object {
        const val TAG = "CycleReminder"
        const val REFRESH_JOIN_MS = 30_000L
    }
}
