package app.reelvocab.feature.media.editor2

import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp

@Stable
class TimelineState(
    val totalDurationMs: Long,
    initialPxPerSecond: Float = 64f
) {
    var pxPerSecond by mutableStateOf(initialPxPerSecond)
    var scrollOffset by mutableStateOf(0f)
    var currentTimeMs by mutableStateOf(0L)

    val timelineWidthPx: Float
        get() = (totalDurationMs / 1000f) * pxPerSecond

    fun msToPx(ms: Long): Float = (ms / 1000f) * pxPerSecond
    fun pxToMs(px: Float): Long = ((px / pxPerSecond) * 1000f).toLong()
}

@Composable
fun rememberTimelineState(totalDurationMs: Long): TimelineState {
    return remember(totalDurationMs) { TimelineState(totalDurationMs) }
}
