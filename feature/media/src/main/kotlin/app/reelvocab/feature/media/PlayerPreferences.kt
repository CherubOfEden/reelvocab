package app.reelvocab.feature.media

import android.content.Context
import androidx.media3.common.Player

/** Persisted player preferences. Auto-play defaults to off. */
object PlayerPreferences {
    private const val PREFS = "player_prefs"
    private const val KEY_AUTO_PLAY = "auto_play"
    private const val KEY_SKIP_SECONDS = "skip_seconds"
    private const val KEY_FAST_FORWARD_SPEED = "fast_forward_speed"
    private const val KEY_SLOW_MOTION_SPEED = "slow_motion_speed"
    private const val KEY_REPEAT_MODE = "repeat_mode"

    fun repeatMode(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF)

    fun setRepeatMode(context: Context, mode: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_REPEAT_MODE, mode)
            .apply()
    }

    fun autoPlay(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_PLAY, false)

    fun setAutoPlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_PLAY, enabled)
            .apply()
    }

    fun skipSeconds(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SKIP_SECONDS, 10)

    fun setSkipSeconds(context: Context, seconds: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SKIP_SECONDS, seconds)
            .apply()
    }

    fun fastForwardSpeed(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_FAST_FORWARD_SPEED, 2f)

    fun setFastForwardSpeed(context: Context, speed: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_FAST_FORWARD_SPEED, speed)
            .apply()
    }

    fun slowMotionSpeed(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_SLOW_MOTION_SPEED, 0.5f)

    fun setSlowMotionSpeed(context: Context, speed: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_SLOW_MOTION_SPEED, speed)
            .apply()
    }

    private const val KEY_BACKGROUND_PLAY = "background_play"

    fun backgroundPlay(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_BACKGROUND_PLAY, false)

    fun setBackgroundPlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BACKGROUND_PLAY, enabled)
            .apply()
    }
}
