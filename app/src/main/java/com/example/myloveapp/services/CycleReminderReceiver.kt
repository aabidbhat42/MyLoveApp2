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
            // Direct calls have no PendingResult. Wait until the refresh finishes so a later
            // test cannot observe a half-updated schedule, and so Room stays off the main thread.
            work.join()
        }
    }

    private companion object {
        const val TAG = "CycleReminder"
    }
}
