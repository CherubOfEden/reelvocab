package app.reelvocab.core.data.bubble

data class BubbleSettings(
    val sleepOpacity: Float = 0.08f,
    val autoSleepSeconds: Int = 0,
    val recordingOpacity: Float = 0.1f,
    val watermarkMode: String = "icon",
    val watermarkText: String = "",
    val bubbleTap: String = "menu",
    val defaultMode: String = "smart_copy",
    val menuModes: String = DEFAULT_MENU_MODES,
    val watermarkFontSize: Float = 12f,
    val bubbleBorderSize: Float = 1.5f,
    val watermarkLines: Int = 1,
    val watermarkLayoutMode: String = "stacked", // "stacked" or "linear"
    val watermarkTextAlign: String = "center", // "left", "center", "right"
    val watermarkImageUri: String = "",
    val watermarkImageSize: Float = 48f,
) {
    fun validated(): BubbleSettings {
        val validDefaultMode = if (
            defaultMode in listOf("smart_copy", "smart_ok", "guided_lines", "quick_words", "video", "audio")
        ) {
            defaultMode
        } else {
            "smart_copy"
        }
        val defaultCaptureMode = CaptureMode.fromStorage(validDefaultMode) ?: CaptureMode.SmartCopy
        val enabledModes = parseMenuModes(menuModes).ifEmpty { CaptureMode.entries.toList() }
        val validMenuModes = encodeMenuModes(enabledModes + defaultCaptureMode)
        return copy(
            sleepOpacity = sleepOpacity.coerceIn(0f, 0.3f),
            autoSleepSeconds = if (autoSleepSeconds in listOf(0, 5, 10, 30)) autoSleepSeconds else 0,
            recordingOpacity = recordingOpacity.coerceIn(0f, 1f),
            watermarkMode = if (watermarkMode in listOf("icon", "text", "image")) watermarkMode else "icon",
            watermarkText = if (watermarkText.length <= 100) watermarkText else watermarkText.take(100),
            bubbleTap = if (bubbleTap in listOf("menu", "default")) bubbleTap else "menu",
            defaultMode = validDefaultMode,
            menuModes = validMenuModes,
            watermarkFontSize = watermarkFontSize.coerceIn(8f, 24f),
            bubbleBorderSize = bubbleBorderSize.coerceIn(0f, 5f),
            watermarkLines = watermarkLines.coerceIn(1, 5),
            watermarkLayoutMode = if (watermarkLayoutMode in listOf("stacked", "linear")) watermarkLayoutMode else "stacked",
            watermarkTextAlign = if (watermarkTextAlign in listOf("left", "center", "right")) watermarkTextAlign else "center",
            watermarkImageSize = watermarkImageSize.coerceIn(24f, 96f)
        )
    }
}
