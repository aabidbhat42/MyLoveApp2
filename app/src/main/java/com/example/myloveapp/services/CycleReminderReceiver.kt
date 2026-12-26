package com.example.myloveapp.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Recomputes reminders after boot, a clock change, or a time-zone change. */
class CycleReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        Thread {
            try {
                CycleCareScheduler(context.applicationContext).refreshFromStoredRecords()
            } catch (_: Exception) {
                // A failed recompute must not crash the process. Opening the app schedules again.
            } finally {
                // goAsync() is null when the receiver is invoked outside a real broadcast.
                pending?.finish()
            }
        }.start()
    }
}