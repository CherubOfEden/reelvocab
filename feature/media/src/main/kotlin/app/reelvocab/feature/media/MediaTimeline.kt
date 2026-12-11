package app.reelvocab.feature.media

data class Clip(
    val srcStartMs: Long,
    val srcEndMs: Long,
) {
    val durationMs: Long get() = (srcEndMs - srcStartMs).coerceAtLeast(0L)
}

data class EditState(
    val clips: List<Clip>,
    val history: List<List<Clip>> = emptyList(),
    val redoStack: List<List<Clip>> = emptyList(),
) {
    val durationMs: Long
        get() = clips.sumOf { it.durationMs }

    fun splitAt(timelineMs: Long): Result<EditState> {
        var accumulated = 0L
        for ((index, clip) in clips.withIndex()) {
            val clipDuration = clip.durationMs
            if (timelineMs in accumulated..(accumulated + clipDuration)) {
                val offsetInClip = timelineMs - accumulated
                if (offsetInClip < 200L || offsetInClip > clipDuration - 200L) {
                    return Result.failure(IllegalArgumentException("Split point too close to clip edge (< 200ms)"))
                }
                val splitPoint = clip.srcStartMs + offsetInClip
                val leftClip = Clip(clip.srcStartMs, splitPoint)
                val rightClip = Clip(splitPoint, clip.srcEndMs)
                val newClips = clips.toMutableList().apply {
                    removeAt(index)
                    add(index, rightClip)
                    add(index, leftClip)
                }
                return Result.success(pushHistory(newClips))
            }
            accumulated += clipDuration
        }
        return Result.failure(IllegalArgumentException("Timeline position out of bounds"))
    }

    fun delete(index: Int): Result<EditState> {
        if (clips.size <= 1) {
            return Result.failure(IllegalStateException("Cannot delete the last remaining clip"))
        }
        if (index !in clips.indices) {
            return Result.failure(IndexOutOfBoundsException("Clip index out of bounds"))
        }
        val newClips = clips.toMutableList().apply { removeAt(index) }
        return Result.success(pushHistory(newClips))
    }

    fun undo(): EditState {
        if (history.isEmpty()) return this
        val previous = history.last()
        val newHistory = history.dropLast(1)
        val newRedo = listOf(clips) + redoStack
        return copy(clips = previous, history = newHistory, redoStack = newRedo)
    }

    fun redo(): EditState {
        if (redoStack.isEmpty()) return this
        val next = redoStack.first()
        val newRedo = redoStack.drop(1)
        val newHistory = (history + listOf(clips)).takeLast(50)
        return copy(clips = next, history = newHistory, redoStack = newRedo)
    }

    fun timelineToSource(timelineMs: Long): Pair<Int, Long>? {
        var accumulated = 0L
        for ((index, clip) in clips.withIndex()) {
            val clipDuration = clip.durationMs
            if (timelineMs in accumulated..(accumulated + clipDuration)) {
                val offset = timelineMs - accumulated
                return Pair(index, clip.srcStartMs + offset)
            }
            accumulated += clipDuration
        }
        clips.lastOrNull()?.let { last ->
            if (timelineMs >= accumulated) {
                return Pair(clips.size - 1, last.srcEndMs)
            }
        }
        return null
    }

    fun sourceToTimeline(clipIndex: Int, sourceMs: Long): Long? {
        if (clipIndex !in clips.indices) return null
        var accumulated = 0L
        for (i in 0 until clipIndex) {
            accumulated += clips[i].durationMs
        }
        val clip = clips[clipIndex]
        val offset = (sourceMs - clip.srcStartMs).coerceIn(0L, clip.durationMs)
        return accumulated + offset
    }

    private fun pushHistory(newClips: List<Clip>): EditState {
        val newHistory = (history + listOf(clips)).takeLast(50)
        return copy(clips = newClips, history = newHistory, redoStack = emptyList())
    }
}
