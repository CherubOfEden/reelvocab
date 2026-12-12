package app.reelvocab.feature.media.editor2

import app.reelvocab.feature.media.editor2.model.CropRect
import kotlin.math.abs

/**
 * Get the initial rectangle for a locked aspect ratio.
 * Fits the ratio centered in the full frame.
 */
fun initialRectFor(ratio: Float): CropRect {
    val full = CropRect.Full
    if (ratio == 0f) return full // Freehand

    val fullAspect = full.width / full.height
    if (abs(fullAspect - ratio) < 0.001f) return full

    return if (fullAspect > ratio) {
        // Wider than ratio, constrain width
        val newWidth = full.height * ratio
        val delta = (full.width - newWidth) / 2
        CropRect(delta, 0f, 1f - delta, 1f)
    } else {
        // Taller than ratio, constrain height
        val newHeight = full.width / ratio
        val delta = (full.height - newHeight) / 2
        CropRect(0f, delta, 1f, 1f - delta)
    }
}

/**
 * Lock the crop to a specific aspect ratio.
 * Returns the new crop rect with the ratio applied.
 */
fun lockToRatio(rect: CropRect, ratio: Float): CropRect {
    if (ratio == 0f) return rect // Freehand mode

    val current = rect
    val currentAspect = current.width / current.height

    if (abs(currentAspect - ratio) < 0.01f) return current

    return if (currentAspect > ratio) {
        // Need to reduce width
        val newWidth = current.height * ratio
        val delta = (current.width - newWidth) / 2
        CropRect(
            current.left + delta,
            current.top,
            current.right - delta,
            current.bottom
        ).normalized()
    } else {
        // Need to reduce height
        val newHeight = current.width / ratio
        val delta = (current.height - newHeight) / 2
        CropRect(
            current.left,
            current.top + delta,
            current.right,
            current.bottom - delta
        ).normalized()
    }
}

/**
 * Reset the crop to full frame.
 */
fun resetCrop(): CropRect = CropRect.Full

/**
 * Apply the crop to create a new project.
 */
fun applyCrop(project: app.reelvocab.feature.media.editor2.model.Project, crop: CropRect): app.reelvocab.feature.media.editor2.model.Project {
    return project.copy(crop = crop)
}