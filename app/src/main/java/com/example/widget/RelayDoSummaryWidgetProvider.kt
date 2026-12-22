package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Home Screen Widget — "RelayDo Quick Pulse":
 * Compact summary card displaying Active, Overdue, and Done counters alongside the top
 * urgent/due Inbox task with one-tap Complete and + Assign launch actions.
 */
class RelayDoSummaryWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        RelayDoWidgetUpdater.updateAll(context, force = false)
        WidgetSyncWorker.enqueueRefresh(context, manual = false)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val snapshot = WidgetSnapshotStore.read(context)
        appWidgetManager.updateAppWidget(
            appWidgetId,
            RelayDoWidgetUpdater.buildSummaryRemoteViews(context, snapshot)
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (!RelayDoWidgetUpdater.handleWidgetBroadcast(this, context, intent)) {
            super.onReceive(context, intent)
        }
    }
}
