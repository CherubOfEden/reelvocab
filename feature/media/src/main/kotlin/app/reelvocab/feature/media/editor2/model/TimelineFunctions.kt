package app.reelvocab.feature.media.editor2.model

import app.reelvocab.feature.media.editor2.model.Clip
import app.reelvocab.feature.media.editor2.model.TextItem

object TimelineFunctions {

    fun timelineDuration(clips: List<Clip>): Long {
        return clips.sumOf { it.durationMs }
    }

    /**
     * Maps a timeline position in ms to (clipIndex, sourceMs).
     * Boundaries belong to the next clip; the final end belongs to the last clip.
     */
    fun timelineToSource(clips: List<Clip>, timelineMs: Long): Pair<Int, Long>? {
        if (clips.isEmpty()) return null
        if (timelineMs < 0L) return Pair(0, clips.first().srcStartMs)

        var accumulated = 0L
        for (i in clips.indices) {
            val clip = clips[i]
            val dur = clip.durationMs
            val isLast = i == clips.lastIndex
            if (timelineMs < accumulated + dur || (isLast && timelineMs == accumulated + dur)) {
                val offset = timelineMs - accumulated
                return Pair(i, clip.srcStartMs + offset)
            }
            accumulated += dur
        }
        val last = clips.last()
        return Pair(clips.lastIndex, last.srcEndMs)
    }

    /**
     * Maps (clipIndex, sourceMs) to project timeline position in ms.
     */
    fun sourceToTimeline(clips: List<Clip>, clipIndex: Int, sourceMs: Long): Long? {
        if (clipIndex !in clips.indices) return null
        var accumulated = 0L
        for (i in 0 until clipIndex) {
            accumulated += clips[i].durationMs
        }
        val clip = clips[clipIndex]
        val offset = (sourceMs - clip.srcStartMs).coerceIn(0L, clip.durationMs)
        return accumulated + offset
    }

    /**
     * Splits a clip at the given timeline position.
     * Refused if either piece would be shorter than 500ms.
     */
    fun splitClip(clips: List<Clip>, timelineMs: Long): Result<List<Clip>> {
        var accumulated = 0L
        for (i in clips.indices) {
            val clip = clips[i]
            val dur = clip.durationMs
            if (timelineMs in accumulated..(accumulated + dur)) {
                val offset = timelineMs - accumulated
                if (offset < 500L || dur - offset < 500L) {
                    return Result.failure(IllegalArgumentException("Move the line away from the edge"))
                }
                val splitPoint = clip.srcStartMs + offset
                val first = Clip(clip.srcStartMs, splitPoint)
                val second = Clip(splitPoint, clip.srcEndMs)
                val newClips = clips.toMutableList().apply {
                    removeAt(i)
                    add(i, second)
                    add(i, first)
                }
                return Result.success(newClips)
            }
            accumulated += dur
        }
        return Result.failure(IllegalArgumentException("Timeline position out of bounds"))
    }

    /**
     * Splits a text item at the given timeline position.
     * Refused if either piece would be shorter than 300ms.
     */
    fun splitText(texts: List<TextItem>, id: String, timelineMs: Long, newIdGenerator: () -> String): Result<List<TextItem>> {
        val index = texts.indexOfFirst { it.id == id }
        if (index == -1) return Result.failure(IllegalArgumentException("Text not found"))

        val item = texts[index]
        if (timelineMs <= item.startMs || timelineMs >= item.endMs) {
            return Result.failure(IllegalArgumentException("Playhead outside text range"))
        }
        if (timelineMs - item.startMs < 300L || item.endMs - timelineMs < 300L) {
            return Result.failure(IllegalArgumentException("Move the line away from the edge"))
        }

        val first = item.copy(endMs = timelineMs)
        val second = item.copy(id = newIdGenerator(), startMs = timelineMs)
        val newTexts = texts.toMutableList().apply {
            removeAt(index)
            add(index, second)
            add(index, first)
        }
        return Result.success(newTexts)
    }

    /**
     * Deletes a clip at the given index, closes the gap, and ripples all texts.
     * Refused if only 1 clip remains.
     */
    fun deleteClipWithRipple(
        clips: List<Clip>,
        texts: List<TextItem>,
        index: Int
    ): Result<Pair<List<Clip>, List<TextItem>>> {
        if (clips.size <= 1) {
            return Result.failure(IllegalStateException("A video needs at least one clip"))
        }
        if (index !in clips.indices) {
            return Result.failure(IndexOutOfBoundsException("Invalid clip index"))
        }

        var delStart = 0L
        for (i in 0 until index) {
            delStart += clips[i].durationMs
        }
        val delLen = clips[index].durationMs
        val delEnd = delStart + delLen

        val newClips = clips.toMutableList().apply { removeAt(index) }
        val newTexts = rippleTexts(texts, delStart, delEnd)

        return Result.success(Pair(newClips, newTexts))
    }

    fun rippleTexts(texts: List<TextItem>, delStart: Long, delEnd: Long): List<TextItem> {
        val delLen = delEnd - delStart
        return texts.mapNotNull { item ->
            when {
                // Entirely before deleted range
                item.endMs <= delStart -> item
                // Entirely inside deleted range -> removed
                item.startMs >= delStart && item.endMs <= delEnd -> null
                // Entirely after deleted range -> shift left
                item.startMs >= delEnd -> item.copy(
                    startMs = item.startMs - delLen,
                    endMs = item.endMs - delLen
                )
                // Overlaps start only (starts before, ends inside) -> trim end to delStart
                item.startMs < delStart && item.endMs <= delEnd -> item.copy(endMs = delStart)
                // Overlaps end only (starts inside, ends after) -> trim start to delStart, shift end
                item.startMs >= delStart && item.endMs > delEnd -> item.copy(
                    startMs = delStart,
                    endMs = item.endMs - delLen
                )
                // Spans across entire deleted range (starts before, ends after) -> shrink by delLen
                else -> item.copy(endMs = item.endMs - delLen)
            }
        }
    }

    fun trimText(texts: List<TextItem>, id: String, newStartMs: Long, newEndMs: Long, projectDurationMs: Long): List<TextItem> {
        return texts.map { item ->
            if (item.id == id) {
                val clampedStart = newStartMs.coerceIn(0L, projectDurationMs)
                val clampedEnd = newEndMs.coerceIn(0L, projectDurationMs)
                if (clampedEnd - clampedStart >= 500L) {
                    item.copy(startMs = clampedStart, endMs = clampedEnd)
                } else {
                    item
                }
            } else {
                item
            }
        }
    }

    fun addTextDefaults(
        id: String,
        text: String,
        playheadMs: Long,
        projectDurationMs: Long,
        colorArgb: Int = 0xFFFFFFF0.toInt(), // Ivory default
        bold: Boolean = false,
        sizeFrac: Float = 0.05f,
    ): TextItem {
        val desiredDuration = 3000L
        var start = playheadMs.coerceIn(0L, projectDurationMs)
        var end = (start + desiredDuration).coerceAtMost(projectDurationMs)
        if (end - start < 500L) {
            start = (projectDurationMs - 500L).coerceAtLeast(0L)
            end = projectDurationMs
        }
        return TextItem(
            id = id,
            text = text,
            startMs = start,
            endMs = end,
            cx = 0.5f,
            cy = 0.5f,
            sizeFrac = sizeFrac,
            colorArgb = colorArgb,
            bold = bold,
        )
    }

    /**
     * Assigns each text item to the first non-overlapping lane (0-indexed).
     */
    fun assignLanes(texts: List<TextItem>): Map<String, Int> {
        val lanes = mutableListOf<MutableList<TextItem>>()
        val result = mutableMapOf<String, Int>()

        val sorted = texts.sortedBy { it.startMs }
        for (item in sorted) {
            var assignedLane = -1
            for (laneIndex in lanes.indices) {
                val overlaps = lanes[laneIndex].any { it.overlapsWith(item) }
                if (!overlaps) {
                    assignedLane = laneIndex
                    lanes[laneIndex].add(item)
                    break
                }
            }
            if (assignedLane == -1) {
                assignedLane = lanes.size
                lanes.add(mutableListOf(item))
            }
            result[item.id] = assignedLane
        }
        return result
    }
}
