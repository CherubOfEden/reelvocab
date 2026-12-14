package app.reelvocab.core.data.bubble

/**
 * Clamps the opacity value between 0.0f and 1.0f.
 */
fun clampOpacity(value: Float): Float {
    return value.coerceIn(0f, 1f)
}

/**
 * Trims leading/trailing whitespace and truncates the watermark text to a maximum of 12 characters.
 */
fun sanitizeWatermark(text: String): String {
    val trimmed = text.trim()
    return if (trimmed.length > 12) {
        trimmed.substring(0, 12)
    } else {
        trimmed
    }
}
