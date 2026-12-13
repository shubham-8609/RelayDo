package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OverdueNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(OverdueReminderScheduler.EXTRA_TASK_ID) ?: return
        val entry = OverdueReminderScheduler.getEntry(context, taskId) ?: return
        if (System.currentTimeMillis() >= entry.dueAtMillis) {
            OverdueReminderScheduler.fireAndReschedule(context, entry)
        }
    }
}
