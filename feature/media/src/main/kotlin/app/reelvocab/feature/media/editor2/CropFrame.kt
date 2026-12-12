package app.reelvocab.feature.media.editor2

/**
 * Represents which handle is being dragged.
 */
enum class CropHandle {
    Left,
    Top,
    Right,
    Bottom,
    TopLeft,
    TopRight,
    BottomLeft,
    BottomRight,
    Move, // Drag the whole rectangle inside the crop area
}

/**
 * Normalized crop frame (0..1 coordinates).
 */
data class CropFrame(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    companion object {
        const val InsetMargin = 0.035f

        val Full = CropFrame()
        val Inset = CropFrame(
            left = InsetMargin,
            top = InsetMargin,
            right = 1f - InsetMargin,
            bottom = 1f - InsetMargin,
        )
    }
}