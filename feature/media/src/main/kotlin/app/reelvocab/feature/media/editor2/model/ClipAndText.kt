package app.reelvocab.feature.media.editor2.model

/**
 * Represents a single clip in the project timeline.
 * Clips are ordered by source time and never overlap, minimum 500 ms duration.
 */
data class Clip(
    val srcStartMs: Long,
    val srcEndMs: Long,
) {
    val durationMs: Long
        get() = (srcEndMs - srcStartMs).coerceAtLeast(0L)
}

/**
 * Represents a text item positioned within the project timeline.
 * Text items have associated styling and positioning data.
 */
data class TextItem(
    val id: String,
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val cx: Float,      // Center x as fraction of frame width (0..1)
    val cy: Float,      // Center y as fraction of frame height (0..1)
    val sizeFrac: Float,// Text height as fraction of frame height (0.03 to 0.25)
    val colorArgb: Int, // ARGB color value
    val bold: Boolean,
) {
    /** Duration of the text in milliseconds. */
    val durationMs: Long
        get() = endMs - startMs

    /** Check if this text overlaps with another text's timeline. */
    fun overlapsWith(other: TextItem): Boolean {
        return startMs < other.endMs && endMs > other.startMs
    }
}