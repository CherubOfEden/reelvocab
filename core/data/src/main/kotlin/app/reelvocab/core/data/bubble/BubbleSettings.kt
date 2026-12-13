package app.reelvocab.core.data.bubble

data class BubbleSettings(
    val sleepOpacity: Float = 0.08f, // 0 to 0.3
    val autoSleepSeconds: Int = 0, // 0 (Off), 5, 10, 30
    val recordingOpacity: Float = 0.1f, // 0 to 1.0
    val watermark: String = "icon", // "icon" or custom text
    val bubbleTap: String = "menu", // "menu" or "default"
    val defaultMode: String = "smart_copy", // smart_copy, smart_ok, guided_lines, quick_words, video, audio
) {
    fun validated(): BubbleSettings = copy(
        sleepOpacity = sleepOpacity.coerceIn(0f, 0.3f),
        autoSleepSeconds = if (autoSleepSeconds in listOf(0, 5, 10, 30)) autoSleepSeconds else 0,
        recordingOpacity = recordingOpacity.coerceIn(0f, 1f),
        watermark = if (watermark.length <= 12) watermark else watermark.take(12),
        bubbleTap = if (bubbleTap in listOf("menu", "default")) bubbleTap else "menu",
        defaultMode = if (defaultMode in listOf("smart_copy", "smart_ok", "guided_lines", "quick_words", "video", "audio")) defaultMode else "smart_copy"
    )
}
