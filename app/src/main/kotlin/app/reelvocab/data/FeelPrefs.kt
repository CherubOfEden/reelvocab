package app.reelvocab.data

import android.content.Context

object FeelPrefs {

    private const val PREFS = "feel"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_REDUCE_MOTION = "reduce_motion"

    fun hapticsEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTICS, false)

    fun setHapticsEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    fun reduceMotion(context: Context): Boolean =
        prefs(context).getBoolean(KEY_REDUCE_MOTION, false)

    fun setReduceMotion(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
