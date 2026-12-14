package app.reelvocab.feature.capture

import android.app.Activity
import android.os.Bundle
import android.provider.Settings

/**
 * Ghost activity launched via Quick Settings tile startActivityAndCollapse to collapse
 * the panel and toggle the bubble without triggering PiP mode in foreground video apps.
 */
class TileGhostActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            if (CaptureSessionService.isRunning) {
                CaptureSessionService.turnOff(this)
            } else if (Settings.canDrawOverlays(this)) {
                CaptureSessionService.startPill(this)
            }
            BubbleTileService.refreshTile(this)
        } catch (_: Throwable) {
            // Ignore.
        }
        
        finish()
        overridePendingTransition(0, 0)
    }
}
