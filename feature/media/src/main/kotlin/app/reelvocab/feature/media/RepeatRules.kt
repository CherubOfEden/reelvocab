package app.reelvocab.feature.media

import androidx.media3.common.Player

/**
 * Deterministic repeat handling driven by the saved global setting, independent of the
 * player's native repeat mode (which is kept at REPEAT_MODE_OFF so we fully control it).
 */
internal object RepeatRules {

    enum class Action { STOP, LOOP, ADVANCE_PLAY, ADVANCE_PAUSED }

    fun onItemFinished(repeatMode: Int, autoPlay: Boolean): Action = when (repeatMode) {
        Player.REPEAT_MODE_ONE -> Action.LOOP
        Player.REPEAT_MODE_ALL -> if (autoPlay) Action.ADVANCE_PLAY else Action.ADVANCE_PAUSED
        else -> Action.STOP
    }

    /**
     * A non-last item finished and the player auto-advanced to the next one.
     * Returns true if the finished item was kept (STOP/LOOP), so the caller should not
     * treat the transition as a normal advance.
     */
    fun handleAutoAdvance(player: Player, action: Action, finishedIndex: Int): Boolean {
        when (action) {
            Action.STOP -> {
                if (finishedIndex < 0) return false
                player.pause()
                player.seekTo(finishedIndex, 0L)
                player.playWhenReady = false
                return true
            }
            Action.LOOP -> {
                if (finishedIndex < 0) return false
                player.seekTo(finishedIndex, 0L)
                player.play()
                return true
            }
            Action.ADVANCE_PAUSED -> {
                player.pause()
                player.playWhenReady = false
            }
            Action.ADVANCE_PLAY -> Unit
        }
        return false
    }

    /** The last item finished and the player reached STATE_ENDED. */
    fun handleEnded(player: Player, action: Action) {
        when (action) {
            Action.STOP -> {
                player.seekTo(player.currentMediaItemIndex, 0L)
                player.playWhenReady = false
            }
            Action.LOOP -> {
                player.seekTo(player.currentMediaItemIndex, 0L)
                player.play()
            }
            Action.ADVANCE_PLAY -> {
                player.seekTo(0, 0L)
                player.play()
            }
            Action.ADVANCE_PAUSED -> {
                player.seekTo(0, 0L)
                player.playWhenReady = false
            }
        }
    }
}
