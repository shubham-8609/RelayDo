package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.RelayFormatters
import com.example.domain.model.TaskImportance
import com.example.notifications.OverdueReminderScheduler
import com.example.notifications.RelayDoNotificationManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

object RelayDoWidgetActions {
    const val ACTION_COMPLETE_TASK = "com.example.widget.ACTION_COMPLETE_TASK"
    const val ACTION_REFRESH_WIDGETS = "com.example.widget.ACTION_REFRESH_WIDGETS"
    const val EXTRA_WIDGET_TASK_ID = "extra_widget_task_id"
}

object RelayDoWidgetUpdater {
    @Volatile
    private var lastRenderedSignature: String? = null

    internal fun computeSummarySignature(
        snapshot: WidgetStateSnapshot,
        widgetIds: IntArray,
        nowMillis: Long
    ): String {
        val topTask = snapshot.tasks.firstOrNull()
        val isTopOverdue = topTask != null && topTask.dueAtMillis in 1L..nowMillis
        val syncBucket = if (snapshot.updatedAtMillis > 0L) {
            ((nowMillis - snapshot.updatedAtMillis).coerceAtLeast(0L) / 300_000L)
        } else {
            -1L
        }
        return buildString {
            append(widgetIds.joinToString(","))
            append('|').append(snapshot.isSignedIn)
            append('|').append(snapshot.activeCount)
            append('|').append(snapshot.overdueCount)
            append('|').append(snapshot.completedCount)
            append('|').append(snapshot.teamsCount)
            append('|').append(topTask?.id.orEmpty())
            append('|').append(topTask?.title.orEmpty())
            append('|').append(topTask?.importance.orEmpty())
            append('|').append(topTask?.assignerName.orEmpty())
            append('|').append(topTask?.dueAtMillis ?: 0L)
            append('|').append(isTopOverdue)
            append('|').append(syncBucket)
        }
    }

    fun updateAll(context: Context, force: Boolean = false) {
        val appContext = context.applicationContext
        val manager = AppWidgetManager.getInstance(appContext)
        val summaryIds = manager.getAppWidgetIds(
            ComponentName(appContext, RelayDoSummaryWidgetProvider::class.java)
        )
        if (summaryIds.isEmpty()) {
            lastRenderedSignature = null
            return
        }

        val snapshot = WidgetSnapshotStore.read(appContext)
        val now = System.currentTimeMillis()
        val signature = computeSummarySignature(snapshot, summaryIds, now)
        if (!force && signature == lastRenderedSignature) {
            return
        }
        lastRenderedSignature = signature

        val views = buildSummaryRemoteViews(appContext, snapshot, now)
        summaryIds.forEach { id ->
            manager.updateAppWidget(id, views)
        }
    }

    internal fun buildSummaryRemoteViews(
        context: Context,
        snapshot: WidgetStateSnapshot,
        now: Long = System.currentTimeMillis()
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_relaydo_summary)

        views.setOnClickPendingIntent(R.id.widget_summary_root, openInboxPendingIntent(context, 1001))
        views.setOnClickPendingIntent(R.id.widget_summary_assign_btn, openAssignPendingIntent(context, 1002))
        views.setOnClickPendingIntent(R.id.widget_summary_refresh, refreshBroadcastPendingIntent(context, 1003))

        if (!snapshot.isSignedIn) {
            views.setTextViewText(R.id.widget_summary_subtitle, "Tap to sign in")
            views.setTextViewText(R.id.widget_summary_active_count, "0")
            views.setTextViewText(R.id.widget_summary_overdue_count, "0")
            views.setTextViewText(R.id.widget_summary_done_count, "0")
            views.setProgressBar(R.id.widget_summary_progress, 100, 0, false)
            views.setViewVisibility(R.id.widget_summary_progress, android.view.View.VISIBLE)
            views.setViewVisibility(R.id.widget_summary_progress_overdue, android.view.View.GONE)
            views.setViewVisibility(R.id.widget_summary_badges_row, android.view.View.GONE)
            views.setViewVisibility(R.id.widget_summary_complete_btn, android.view.View.GONE)
            views.setImageViewResource(R.id.widget_summary_top_dot, R.drawable.widget_bg_bar_medium)
            views.setTextViewText(R.id.widget_summary_top_title, "Sign in with Google")
            views.setTextViewText(R.id.widget_summary_top_meta, "Sync teams, tasks & lockscreen alerts")
            views.setOnClickPendingIntent(R.id.widget_summary_top_task_box, openInboxPendingIntent(context, 1004))
            return views
        }

        val syncAge = if (snapshot.updatedAtMillis > 0L) {
            val mins = ((now - snapshot.updatedAtMillis).coerceAtLeast(0L) / 60_000L)
            if (mins < 1L) "just now" else "${mins}m ago"
        } else {
            "live"
        }
        views.setTextViewText(
            R.id.widget_summary_subtitle,
            "${snapshot.teamsCount} team${if (snapshot.teamsCount == 1) "" else "s"} • $syncAge"
        )
        views.setTextViewText(R.id.widget_summary_active_count, snapshot.activeCount.toString())
        views.setTextViewText(R.id.widget_summary_overdue_count, snapshot.overdueCount.toString())
        val hasOverdue = snapshot.overdueCount > 0
        val overdueFgColor = ContextCompat.getColor(
            context,
            if (hasOverdue) R.color.widget_on_error_container else R.color.widget_text_primary
        )
        views.setTextColor(R.id.widget_summary_overdue_count, overdueFgColor)
        views.setTextColor(
            R.id.widget_summary_overdue_label,
            ContextCompat.getColor(
                context,
                if (hasOverdue) R.color.widget_on_error_container else R.color.widget_text_secondary
            )
        )
        views.setInt(
            R.id.widget_summary_overdue_box,
            "setBackgroundResource",
            if (hasOverdue) R.drawable.widget_bg_pill_error else R.drawable.widget_bg_pill_neutral
        )
        views.setTextViewText(R.id.widget_summary_done_count, snapshot.completedCount.toString())

        val totalTracked = (snapshot.activeCount + snapshot.completedCount).coerceAtLeast(0)
        val progressPercent = if (totalTracked == 0) 0 else ((snapshot.completedCount * 100) / totalTracked).coerceIn(0, 100)
        views.setViewVisibility(R.id.widget_summary_progress, if (hasOverdue) android.view.View.GONE else android.view.View.VISIBLE)
        views.setViewVisibility(R.id.widget_summary_progress_overdue, if (hasOverdue) android.view.View.VISIBLE else android.view.View.GONE)
        views.setProgressBar(
            if (hasOverdue) R.id.widget_summary_progress_overdue else R.id.widget_summary_progress,
            100,
            progressPercent,
            false
        )

        val topTask = snapshot.tasks.firstOrNull()
        if (topTask == null) {
            views.setViewVisibility(R.id.widget_summary_badges_row, android.view.View.GONE)
            views.setViewVisibility(R.id.widget_summary_complete_btn, android.view.View.GONE)
            views.setImageViewResource(R.id.widget_summary_top_dot, R.drawable.widget_bg_bar_low)
            views.setTextViewText(R.id.widget_summary_top_title, "All caught up!")
            val emptyMeta = if (snapshot.completedCount > 0) {
                "${snapshot.completedCount} completed • Tap + Assign to delegate"
            } else {
                "Tap + Assign to delegate a task"
            }
            views.setTextViewText(R.id.widget_summary_top_meta, emptyMeta)
            views.setTextColor(
                R.id.widget_summary_top_meta,
                ContextCompat.getColor(context, R.color.widget_text_secondary)
            )
            views.setOnClickPendingIntent(R.id.widget_summary_top_task_box, openInboxPendingIntent(context, 1004))
        } else {
            val isTopOverdue = topTask.dueAtMillis in 1L..now
            val imp = topTask.importanceEnum()
            views.setViewVisibility(R.id.widget_summary_badges_row, android.view.View.VISIBLE)
            views.setViewVisibility(R.id.widget_summary_complete_btn, android.view.View.VISIBLE)
            views.setImageViewResource(R.id.widget_summary_top_dot, barForImportance(imp))

            // Priority micro-pill
            views.setTextViewText(R.id.widget_summary_priority_pill, imp.label.uppercase())
            views.setInt(
                R.id.widget_summary_priority_pill,
                "setBackgroundResource",
                if (imp == TaskImportance.URGENT) R.drawable.widget_bg_pill_error else R.drawable.widget_bg_pill_chip
            )
            views.setTextColor(
                R.id.widget_summary_priority_pill,
                ContextCompat.getColor(
                    context,
                    if (imp == TaskImportance.URGENT) R.color.widget_on_error_container else R.color.widget_on_accent_container
                )
            )

            // Due micro-pill
            val dueText = RelayFormatters.formatDueRelative(topTask.dueAtMillis, now).ifBlank { "Scheduled" }
            views.setTextViewText(R.id.widget_summary_due_pill, dueText)
            views.setInt(
                R.id.widget_summary_due_pill,
                "setBackgroundResource",
                if (isTopOverdue) R.drawable.widget_bg_pill_error else R.drawable.widget_bg_pill_chip
            )
            views.setTextColor(
                R.id.widget_summary_due_pill,
                ContextCompat.getColor(
                    context,
                    if (isTopOverdue) R.color.widget_on_error_container else R.color.widget_on_accent_container
                )
            )

            views.setTextViewText(R.id.widget_summary_top_title, topTask.title)
            val sender = RelayFormatters.compactPersonName(topTask.assignerName)
            val metaText = listOfNotNull(
                sender.takeIf { it.isNotBlank() }?.let { "From $it" },
                topTask.groupName.takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { dueText }
            views.setTextViewText(R.id.widget_summary_top_meta, metaText)
            views.setTextColor(
                R.id.widget_summary_top_meta,
                ContextCompat.getColor(context, R.color.widget_text_secondary)
            )
            views.setOnClickPendingIntent(
                R.id.widget_summary_top_task_box,
                openTaskPendingIntent(context, topTask.id, 1005)
            )
            views.setOnClickPendingIntent(
                R.id.widget_summary_complete_btn,
                completeTaskPendingIntent(context, topTask.id, 1006)
            )
        }
        return views
    }

    private fun barForImportance(importance: TaskImportance): Int = when (importance) {
        TaskImportance.URGENT -> R.drawable.widget_bg_bar_urgent
        TaskImportance.HIGH -> R.drawable.widget_bg_bar_high
        TaskImportance.MEDIUM -> R.drawable.widget_bg_bar_medium
        TaskImportance.LOW -> R.drawable.widget_bg_bar_low
    }

    private fun openInboxPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RelayDoNotificationManager.EXTRA_TARGET_TAB, "INBOX")
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openTaskPendingIntent(context: Context, taskId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RelayDoNotificationManager.EXTRA_TASK_ID, taskId)
            putExtra(RelayDoNotificationManager.EXTRA_TARGET_TAB, "INBOX")
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openAssignPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(RelayDoNotificationManager.EXTRA_OPEN_ASSIGN, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun completeTaskPendingIntent(context: Context, taskId: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, RelayDoSummaryWidgetProvider::class.java).apply {
            action = RelayDoWidgetActions.ACTION_COMPLETE_TASK
            putExtra(RelayDoWidgetActions.EXTRA_WIDGET_TASK_ID, taskId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun refreshBroadcastPendingIntent(
        context: Context,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, RelayDoSummaryWidgetProvider::class.java).apply {
            action = RelayDoWidgetActions.ACTION_REFRESH_WIDGETS
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private val receiverScope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, t ->
            com.example.data.logging.RelayDiagnostics.recordError("WidgetHelpers", "Unhandled widget error", t)
        }
    )

    internal fun handleWidgetBroadcast(
        receiver: BroadcastReceiver,
        context: Context,
        intent: Intent
    ): Boolean {
        val action = intent.action ?: return false
        if (action != RelayDoWidgetActions.ACTION_COMPLETE_TASK &&
            action != RelayDoWidgetActions.ACTION_REFRESH_WIDGETS
        ) {
            return false
        }
        val appContext = context.applicationContext
        val pendingResult = receiver.goAsync()
        receiverScope.launch {
            try {
                withTimeout(8_000L) {
                    when (action) {
                        RelayDoWidgetActions.ACTION_COMPLETE_TASK -> {
                            val taskId = intent.getStringExtra(RelayDoWidgetActions.EXTRA_WIDGET_TASK_ID).orEmpty()
                            if (taskId.isNotBlank()) {
                                val removed = WidgetSnapshotStore.markTaskCompletedOptimistically(appContext, taskId)
                                updateAll(appContext, force = true)
                                if (removed != null) {
                                    WidgetSyncWorker.enqueueCompleteTask(appContext, removed)
                                } else {
                                    WidgetSyncWorker.enqueueRefresh(appContext, manual = true)
                                }
                            }
                        }
                        RelayDoWidgetActions.ACTION_REFRESH_WIDGETS -> {
                            updateAll(appContext, force = true)
                            WidgetSyncWorker.enqueueRefresh(appContext, manual = true)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
        return true
    }
}
