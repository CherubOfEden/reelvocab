package app.reelvocab.feature.media

import android.content.Context

/** Persisted player preferences. Auto-play defaults to off. */
object PlayerPreferences {
    private const val PREFS = "player_prefs"
    private const val KEY_AUTO_PLAY = "auto_play"

    fun autoPlay(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_PLAY, false)

    fun setAutoPlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_PLAY, enabled)
            .apply()
    }
}
