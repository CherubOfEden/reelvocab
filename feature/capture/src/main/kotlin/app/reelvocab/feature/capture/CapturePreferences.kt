package app.reelvocab.feature.capture

import android.content.Context
import app.reelvocab.core.data.bubble.BubbleSettings

enum class PipCaptureMode(val storage: String) {
    WordsOnly("words"),
    Video("video"),
    Audio("audio"),
    All("all"),
    ;

    companion object {
        fun fromStorage(value: String?): PipCaptureMode =
            entries.firstOrNull { it.storage == value } ?: WordsOnly
    }
}

enum class WordCaptureMode(val storage: String) {
    Ask("ask"),
    SmartCopy("smart_copy"),
    SmartOk("smart_ok"),
    GuidedLines("guided_lines"),
    QuickWords("quick_words"),
    ;

    val isSmart: Boolean
        get() = this == SmartCopy || this == SmartOk

    companion object {
        fun fromStorage(value: String?): WordCaptureMode? =
            entries.firstOrNull { it.storage == value }
    }
}

enum class PermissionPolicy { OncePerSession, AskEveryTime }

object CapturePreferences {

    private const val PREFS = "capture_prefs"
    private const val KEY_PIP_MODE = "pip_mode"
    private const val KEY_WORD_MODE = "word_mode"
    private const val KEY_AUDIO_SOURCE = "audio_source"
    private const val KEY_CROP_OVERLAY = "crop_overlay"
    private const val KEY_CROP_STYLE = "crop_style"
    private const val KEY_CROP_MASK = "crop_mask"
    private const val KEY_CROP_HINT_SHOWN = "crop_hint_shown"
    private const val KEY_GHOST_OPACITY = "ghost_opacity"
    private const val KEY_RESUME_DELAY = "resume_delay"
    private const val KEY_BUBBLE_X = "bubble_x"
    private const val KEY_BUBBLE_Y = "bubble_y"

    fun pipMode(context: Context): PipCaptureMode =
        PipCaptureMode.fromStorage(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_PIP_MODE, null),
        )

    fun setPipMode(context: Context, mode: PipCaptureMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIP_MODE, mode.storage)
            .apply()
    }

    fun wordCaptureMode(context: Context): WordCaptureMode =
        WordCaptureMode.fromStorage(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_WORD_MODE, null),
        ) ?: WordCaptureMode.Ask

    fun setWordCaptureMode(context: Context, mode: WordCaptureMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_WORD_MODE, mode.storage)
            .apply()
    }

    fun audioSource(context: Context): AudioSourceMode =
        AudioSourceMode.fromStorage(
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_AUDIO_SOURCE, null),
        )

    fun setAudioSource(context: Context, source: AudioSourceMode) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AUDIO_SOURCE, source.storage)
            .apply()
    }

    fun showCropOverlay(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CROP_OVERLAY, false)

    fun setShowCropOverlay(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CROP_OVERLAY, enabled)
            .apply()
    }

    fun cropStyle(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CROP_STYLE, "swipe") ?: "swipe"

    fun setCropStyle(context: Context, style: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CROP_STYLE, style)
            .apply()
    }

    fun cropMaskEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CROP_MASK, false)

    fun setCropMaskEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CROP_MASK, enabled)
            .apply()
    }

    fun isCropHintShown(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CROP_HINT_SHOWN, false)

    fun setCropHintShown(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_CROP_HINT_SHOWN, true)
            .apply()
    }

    fun ghostOpacity(context: Context): Float =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getFloat(KEY_GHOST_OPACITY, 0.1f)

    fun setGhostOpacity(context: Context, opacity: Float) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_GHOST_OPACITY, opacity.coerceIn(0.03f, 0.4f))
            .apply()
    }

    fun resumeDelayMs(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_RESUME_DELAY, 300L)

    fun setResumeDelayMs(context: Context, delayMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_RESUME_DELAY, delayMs.coerceIn(200L, 3000L))
            .apply()
    }

    fun bubblePosition(context: Context): Pair<Int, Int>? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_BUBBLE_X) || !prefs.contains(KEY_BUBBLE_Y)) return null
        return prefs.getInt(KEY_BUBBLE_X, 0) to prefs.getInt(KEY_BUBBLE_Y, 0)
    }

    fun setBubblePosition(context: Context, x: Int, y: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BUBBLE_X, x)
            .putInt(KEY_BUBBLE_Y, y)
            .apply()
    }

    private const val KEY_BUBBLE_SLEEP_OPACITY = "bubble_sleep_opacity"
    private const val KEY_BUBBLE_AUTO_SLEEP = "bubble_auto_sleep"
    private const val KEY_BUBBLE_RECORDING_OPACITY = "bubble_recording_opacity"
    private const val KEY_BUBBLE_WATERMARK_MODE = "bubble_watermark_mode"
    private const val KEY_BUBBLE_WATERMARK_TEXT = "bubble_watermark_text"
    private const val KEY_BUBBLE_WATERMARK_FONT_SIZE = "bubble_watermark_font_size"
    private const val KEY_BUBBLE_BORDER_SIZE = "bubble_border_size"
    private const val KEY_BUBBLE_WATERMARK_LINES = "bubble_watermark_lines"
    private const val KEY_BUBBLE_WATERMARK_LAYOUT_MODE = "bubble_watermark_layout_mode"
    private const val KEY_BUBBLE_WATERMARK_ALIGN = "bubble_watermark_align"
    private const val KEY_BUBBLE_WATERMARK_IMAGE_URI = "bubble_watermark_image_uri"
    private const val KEY_BUBBLE_WATERMARK_IMAGE_SIZE = "bubble_watermark_image_size"
    private const val KEY_BUBBLE_TAP = "bubble_tap"
    private const val KEY_BUBBLE_DEFAULT_MODE = "bubble_default_mode"

    fun bubbleSettings(context: Context): BubbleSettings {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return BubbleSettings(
            sleepOpacity = prefs.getFloat(KEY_BUBBLE_SLEEP_OPACITY, 0.08f),
            autoSleepSeconds = prefs.getInt(KEY_BUBBLE_AUTO_SLEEP, 0),
            recordingOpacity = prefs.getFloat(KEY_BUBBLE_RECORDING_OPACITY, 0.1f),
            watermarkMode = prefs.getString(KEY_BUBBLE_WATERMARK_MODE, "icon") ?: "icon",
            watermarkText = prefs.getString(KEY_BUBBLE_WATERMARK_TEXT, "") ?: "",
            bubbleTap = prefs.getString(KEY_BUBBLE_TAP, "menu") ?: "menu",
            defaultMode = prefs.getString(KEY_BUBBLE_DEFAULT_MODE, "smart_copy") ?: "smart_copy",
            watermarkFontSize = prefs.getFloat(KEY_BUBBLE_WATERMARK_FONT_SIZE, 12f),
            bubbleBorderSize = prefs.getFloat(KEY_BUBBLE_BORDER_SIZE, 1.5f),
            watermarkLines = prefs.getInt(KEY_BUBBLE_WATERMARK_LINES, 1),
            watermarkLayoutMode = prefs.getString(KEY_BUBBLE_WATERMARK_LAYOUT_MODE, "stacked") ?: "stacked",
            watermarkTextAlign = prefs.getString(KEY_BUBBLE_WATERMARK_ALIGN, "center") ?: "center",
            watermarkImageUri = prefs.getString(KEY_BUBBLE_WATERMARK_IMAGE_URI, "") ?: "",
            watermarkImageSize = prefs.getFloat(KEY_BUBBLE_WATERMARK_IMAGE_SIZE, 48f),
        ).validated()
    }

    fun setBubbleSettings(context: Context, settings: BubbleSettings) {
        val valid = settings.validated()
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putFloat(KEY_BUBBLE_SLEEP_OPACITY, valid.sleepOpacity)
            .putInt(KEY_BUBBLE_AUTO_SLEEP, valid.autoSleepSeconds)
            .putFloat(KEY_BUBBLE_RECORDING_OPACITY, valid.recordingOpacity)
            .putString(KEY_BUBBLE_WATERMARK_MODE, valid.watermarkMode)
            .putString(KEY_BUBBLE_WATERMARK_TEXT, valid.watermarkText)
            .putString(KEY_BUBBLE_TAP, valid.bubbleTap)
            .putString(KEY_BUBBLE_DEFAULT_MODE, valid.defaultMode)
            .putFloat(KEY_BUBBLE_WATERMARK_FONT_SIZE, valid.watermarkFontSize)
            .putFloat(KEY_BUBBLE_BORDER_SIZE, valid.bubbleBorderSize)
            .putInt(KEY_BUBBLE_WATERMARK_LINES, valid.watermarkLines)
            .putString(KEY_BUBBLE_WATERMARK_LAYOUT_MODE, valid.watermarkLayoutMode)
            .putString(KEY_BUBBLE_WATERMARK_ALIGN, valid.watermarkTextAlign)
            .putString(KEY_BUBBLE_WATERMARK_IMAGE_URI, valid.watermarkImageUri)
            .putFloat(KEY_BUBBLE_WATERMARK_IMAGE_SIZE, valid.watermarkImageSize)
            .apply()
    }

    fun registerBubbleListener(
        context: Context,
        listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterBubbleListener(
        context: Context,
        listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener,
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun isSleepTimerKey(key: String?): Boolean = key == KEY_BUBBLE_AUTO_SLEEP

    private const val KEY_PERMISSION_POLICY = "permission_policy"

    fun permissionPolicy(context: Context): PermissionPolicy {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PERMISSION_POLICY, "once")
        return if (value == "once") PermissionPolicy.OncePerSession else PermissionPolicy.AskEveryTime
    }

    fun setPermissionPolicy(context: Context, policy: PermissionPolicy) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PERMISSION_POLICY, if (policy == PermissionPolicy.OncePerSession) "once" else "every").apply()
    }
    fun resetBubblePosition(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_BUBBLE_X)
            .remove(KEY_BUBBLE_Y)
            .apply()
    }
}
