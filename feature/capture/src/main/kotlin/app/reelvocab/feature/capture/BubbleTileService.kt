package app.reelvocab.feature.capture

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

    private fun updateTileState() {
        val tile = qsTile ?: return
        try {
            tile.state = if (CaptureSessionService.isRunning) {
                Tile.STATE_ACTIVE
            } else {
                Tile.STATE_INACTIVE
            }
            tile.label = getString(R.string.tile_label)
            tile.updateTile()
        } catch (_: Throwable) {
            // Tile can be updating while the process restarts; ignore.
        }
    }
}
