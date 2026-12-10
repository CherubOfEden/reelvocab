package app.reelvocab.feature.media

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class RepeatRulesTest {

    @Test
    fun offAlwaysStopsRegardlessOfAutoPlay() {
        assertEquals(
            RepeatRules.Action.STOP,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_OFF, autoPlay = true),
        )
        assertEquals(
            RepeatRules.Action.STOP,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_OFF, autoPlay = false),
        )
    }

    @Test
    fun oneAlwaysLoopsRegardlessOfAutoPlay() {
        assertEquals(
            RepeatRules.Action.LOOP,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_ONE, autoPlay = true),
        )
        assertEquals(
            RepeatRules.Action.LOOP,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_ONE, autoPlay = false),
        )
    }

    @Test
    fun allAdvancesAndPlaysWhenAutoPlayOn() {
        assertEquals(
            RepeatRules.Action.ADVANCE_PLAY,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_ALL, autoPlay = true),
        )
    }

    @Test
    fun allAdvancesPausedWhenAutoPlayOff() {
        assertEquals(
            RepeatRules.Action.ADVANCE_PAUSED,
            RepeatRules.onItemFinished(Player.REPEAT_MODE_ALL, autoPlay = false),
        )
    }
}
