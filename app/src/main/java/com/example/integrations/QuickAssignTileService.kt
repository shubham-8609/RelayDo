package com.example.integrations

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.MainActivity
import com.example.R
import com.example.notifications.RelayDoNotificationManager
import com.example.widget.WidgetSnapshotStore

/**
 * Android Quick Settings Tile ("Relay Task"):
 * One-tap jump straight into Assign Task without hunting for the launcher icon.
 * Compliant with Android 14+ (API 34+) / targetSdk 36 PendingIntent launch restrictions.
 */
class QuickAssignTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTileVisuals()
    }

    override fun onTileAdded() {
        super.onTileAdded()
        refreshTileVisuals()
    }

    override fun onClick() {
        super.onClick()
        val launchAction = {
            val targetIntent = buildQuickAssignIntent(this)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    REQUEST_CODE_QS_ASSIGN,
                    targetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                startActivityAndCollapseLegacy(targetIntent)
            }
        }
        if (isLocked) {
            unlockAndRun(launchAction)
        } else {
            launchAction()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseLegacy(targetIntent: Intent) {
        startActivityAndCollapse(targetIntent)
    }

    private fun refreshTileVisuals() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.qs_tile_label)
        tile.state = Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val snapshot = WidgetSnapshotStore.read(this)
            tile.subtitle = formatTileSubtitle(
                isSignedIn = snapshot.isSignedIn,
                activeCount = snapshot.activeCount,
                overdueCount = snapshot.overdueCount,
                idleFallback = getString(R.string.qs_tile_subtitle_idle)
            )
        }
        tile.updateTile()
    }

    companion object {
        private const val REQUEST_CODE_QS_ASSIGN = 8_101

        fun buildQuickAssignIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(RelayDoNotificationManager.EXTRA_OPEN_ASSIGN, true)
            }

        fun formatTileSubtitle(
            isSignedIn: Boolean,
            activeCount: Int,
            overdueCount: Int,
            idleFallback: String = "Quick assign"
        ): String = when {
            !isSignedIn -> idleFallback
            overdueCount > 0 -> "$overdueCount overdue"
            activeCount > 0 -> "$activeCount active"
            else -> idleFallback
        }

        fun canRequestPinTile(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

        @RequiresApi(Build.VERSION_CODES.TIRAMISU)
        fun requestAddTile(
            context: Context,
            onResult: (Int) -> Unit
        ) {
            val statusBarManager = context.getSystemService(StatusBarManager::class.java) ?: return
            statusBarManager.requestAddTileService(
                ComponentName(context, QuickAssignTileService::class.java),
                context.getString(R.string.qs_tile_label),
                Icon.createWithResource(context, R.drawable.ic_qs_relay_assign),
                context.mainExecutor
            ) { resultCode ->
                onResult(resultCode)
            }
        }
    }
}
