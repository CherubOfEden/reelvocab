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
class BubbleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        try {
            if (CaptureSessionService.isRunning) {
                // Same "Bubble off" action as the B3 drag-to-cancel drop.
                CaptureSessionService.turnOff(this)
                // Instant visual feedback; the service re-syncs on stop too.
                setTileState(Tile.STATE_INACTIVE)
            } else if (Settings.canDrawOverlays(this)) {
                CaptureSessionService.startPill(this)
                setTileState(Tile.STATE_ACTIVE)
            } else {
                openAppForOverlayPermission()
            }
        } catch (_: Throwable) {
            // Never let the tile crash.
        }
        // Force the system to re-read the tile immediately after toggling.
        refreshTile(this)
        // Slide the Quick Settings panel shut (no Activity involved).
        collapsePanel()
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

    /**
     * Collapses the Quick Settings panel without launching any Activity.
     *
     * The public SDK exposes no collapse API for tiles, so we call the platform's
     * [StatusBarManager.collapsePanels] reflectively. It only requires the normal
     * EXPAND_STATUS_BAR permission; if the OS restricts it we simply leave the
     * panel open rather than opening an Activity (which could trigger PiP).
     */
    @SuppressLint("PrivateApi")
    private fun collapsePanel() {
        try {
            val statusBar = getSystemService(StatusBarManager::class.java) ?: return
            val method = statusBar.javaClass.getMethod("collapsePanels")
            method.invoke(statusBar)
        } catch (_: Throwable) {
            // Not permitted on this OS/version; ignore.
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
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
