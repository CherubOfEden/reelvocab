package app.reelvocab.feature.capture

import android.app.Activity
import android.os.Bundle
import android.provider.Settings

/**
 * Transparent activity that toggles the bubble state and then immediately finishes.
 * This is used to collapse the Quick Settings panel from a tile without triggering PiP
 * in other apps, as launching an activity with FLAG_ACTIVITY_NO_USER_ACTION prevents
 * the system from detecting a user-initiated activity transition that would trigger PiP.
 */
class TileToggleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        try {
            if (CaptureSessionService.isRunning) {
                CaptureSessionService.turnOff(this)
            } else if (Settings.canDrawOverlays(this)) {
                CaptureSessionService.startPill(this)
            }
            
            // Force the system to re-read the tile state immediately.
            BubbleTileService.refreshTile(this)
        } catch (_: Throwable) {
            // Ignore.
        }
        
        finish()
        overridePendingTransition(0, 0)
    }
}
