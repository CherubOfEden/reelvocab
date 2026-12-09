package app.reelvocab.feature.media

import android.content.Context

/** Persisted player preferences. Auto-play defaults to off. */
object PlayerPreferences {
    private const val PREFS = "player_prefs"
    private const val KEY_AUTO_PLAY = "auto_play"
    private const val KEY_SKIP_SECONDS = "skip_seconds"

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
}
