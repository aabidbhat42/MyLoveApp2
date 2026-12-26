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
            // No broadcast result to extend. Wait so a direct call finishes before the next
            // test, and so Room is not queried on the main thread.
            work.join(REFRESH_JOIN_MS)
        }
    }

    private companion object {
        const val TAG = "CycleReminder"
        const val REFRESH_JOIN_MS = 5_000L
    }
}
