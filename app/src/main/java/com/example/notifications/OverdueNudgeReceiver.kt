package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.logging.RelayDiagnostics
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class OverdueNudgeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(OverdueReminderScheduler.EXTRA_TASK_ID) ?: return
        val isPreDue = intent.getBooleanExtra(OverdueReminderScheduler.EXTRA_IS_PRE_DUE, false)
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                withTimeout(7_000L) {
                    if (Firebase.auth.currentUser == null) return@withTimeout
                    val entry = OverdueReminderScheduler.getEntry(appContext, taskId) ?: return@withTimeout
                    if (isPreDue) {
                        OverdueReminderScheduler.firePreDueReminder(appContext, entry)
                    } else if (System.currentTimeMillis() >= entry.dueAtMillis) {
                        OverdueReminderScheduler.fireAndReschedule(appContext, entry)
                    }
                }
            } catch (e: Exception) {
                RelayDiagnostics.recordError("OverdueNudgeReceiver", "Failed firing alarm", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val receiverScope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
                RelayDiagnostics.recordError("OverdueNudgeReceiver", "Unhandled coroutine error", t)
            }
        )
    }
}
