package app.reelvocab.feature.media.editor2

import androidx.compose.ui.geometry.Size
import kotlin.math.min

object PreviewMath {
    /**
     * Calculates the largest rectangle of the content's aspect ratio
     * that fits in the area minus margins.
     */
    fun calculatePreviewBox(
        contentW: Int,
        contentH: Int,
        areaW: Float,
        areaH: Float,
        margin: Float = 16f * 3f // Assuming 16dp * density
    ): Size {
        if (contentW == 0 || contentH == 0) return Size.Zero
        val usableW = areaW - 2 * margin
        val usableH = areaH - 2 * margin
        
        val contentAspect = contentW.toFloat() / contentH.toFloat()
        val areaAspect = usableW / usableH
        
        return if (contentAspect > areaAspect) {
            // Fit width
            Size(usableW, usableW / contentAspect)
        } else {
            // Fit height
            Size(usableH * contentAspect, usableH)
        }
    }
}
