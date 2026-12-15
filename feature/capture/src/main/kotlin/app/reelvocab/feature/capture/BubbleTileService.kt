package app.reelvocab.feature.capture

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile that reflects the live state of the floating bubble.
 *
 * The tile process is the same as the app process, so [CaptureSessionService.isRunning]
 * is always read fresh whenever the tile is shown. All work is wrapped defensively so a
 * process kill/restart can never crash the tile.
 */
@SuppressLint("StartActivityAndCollapseDeprecated")
class BubbleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        // Launch the ghost activity via startActivityAndCollapse to collapse the QS panel.
        // FLAG_ACTIVITY_NO_USER_ACTION prevents foreground video apps (like YouTube/Netflix)
        // from entering PiP mode when the QS tile is tapped.
        val intent = Intent(this, TileGhostActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION,
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTileState() {
        setTileState(
            if (CaptureSessionService.isRunning) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE,
        )
    }

    private fun setTileState(state: Int) {
        val tile = qsTile ?: return
        try {
            tile.state = state
            tile.label = getString(R.string.tile_label)
            tile.updateTile()
        } catch (_: Throwable) {
            // Tile can be updating while the process restarts; ignore.
        }
    }

    private fun openAppForOverlayPermission() {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch == null) {
            // Fallback: open the overlay-permission page for this app.
            runCatching {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
            return
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                launch,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(launch)
        }
    }

    companion object {
        /**
         * Forces the system to re-read this tile's state immediately. Safe to call from
         * anywhere in the app; failures (e.g. tile not installed yet) are ignored.
         */
        fun refreshTile(context: Context) {
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(context, BubbleTileService::class.java),
                )
            }
        }

        /** Prompts the system to add this tile to the Quick Settings panel (API 33+). */
        fun requestAddTile(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
            runCatching {
                val statusBar = context.getSystemService(StatusBarManager::class.java) ?: return
                statusBar.requestAddTileService(
                    ComponentName(context, BubbleTileService::class.java),
                    context.getString(R.string.tile_label),
                    Icon.createWithResource(context, R.drawable.ic_capture_scan),
                    context.mainExecutor,
                ) { _ -> }
            }
        }
    }
}
