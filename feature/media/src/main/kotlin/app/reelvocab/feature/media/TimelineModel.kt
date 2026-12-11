package app.reelvocab.feature.media

data class Clip(
    val srcStartMs: Int,
    val srcEndMs: Int,
) {
    require(srcEndMs > srcStartMs) { "clip end must be after start" }
    val durationMs: Int get() = srcEndMs - srcStartMs
}

data class EditState(
    val clips: List<Clip> = emptyList(),
) {
    require(clips.indices.isEmpty() || clips.windows(2).all { a, b -> a.srcEndMs <= b.srcStartMs }) {
        "clips must be in chronological order and non-overlapping"
    }

    val durationMs: Int
        get() = clips.fold(0) { acc, clip -> acc + clip.durationMs }

    data class SplitResult(
        val left: Clip,
        val right: Clip,
        val atSrcMs: Int,
    )

    /** Split the first clip that contains `timelineMs` into left/right parts.
     *  Refused if closer than 200 ms to either edge.
     */
    fun splitAt(timelineMs: Int): EditState.SplitResult? {
        if (timelineMs < 0 || timelineMs > durationMs) return null
        var remaining = timelineMs
        for (clip in clips) {
            if (remaining < clip.durationMs) {
                if (clip.durationMs - remaining < 200 || remaining < 200) return null
                return SplitResult(
                    Clip(clip.srcStartMs, remaining + clip.srcStartMs),
                    Clip(remaining + clip.srcStartMs, clip.srcEndMs),
                    remaining + clip.srcStartMs,
                )
            }
            remaining -= clip.durationMs
        }
        return null
    }

    /** Delete the clip at `index`. Refused if it's the only clip remaining. */
    fun delete(index: Int): EditState? {
        if (clips.size == 1) return null
        val newClips = clips.toList().removeAt(index)
        return copy(clips = newClips)
    }

    /** Map an absolute time in the edited timeline to (clipIndex, sourceOffset).
     *  clipIndex is the 0‑based index into clips; sourceOffset is the position
     *  within that clip’s source range.
     */
    fun timelineToSource(ms: Int): Pair<Int, Int> {
        if (ms < 0 || ms > durationMs) throw IllegalArgumentException("$ms out of range")
        var remaining = ms
        for ( (i, clip) in clips.withIndex() ) {
            if (remaining < clip.durationMs) return Pair(i, remaining - clip.srcStartMs)
            remaining -= clip.durationMs
        }
        throw IllegalArgumentException("$ms out of range")
    }

    /** Map a (clipIndex, sourceOffset) back to absolute timeline position. */
    fun sourceToTimeline(clipIndex: Int, sourceMs: Int): Int {
        require(clipIndex in clips.indices) { "clipIndex $clipIndex out of range" }
        require(sourceMs >= clips[clipIndex].srcStartMs && sourceMs <= clips[clipIndex].srcEndMs) {
            "sourceMs ${sourceMs} out of clip range"
        }
        return (sourceMs - clips[clipIndex].srcStartMs) + clips.take(clipIndex).fold(0) { acc, c -> acc + c.durationMs }
    }

    /** Undo/redo stack limited to 50 states. */
    private data class History(
        val states: List<EditState> = emptyList(),
        val pos: Int = -1, // -1 means before the first state
    ) {
        fun push(state: EditState): History {
            val newStates = if (pos < states.size - 1) {
                states.subList(0, pos + 1) + [state]
            } else {
                states + state
            }
            copy(states = newStates, pos = newStates.indexOf(state))
        }
        fun undo(): EditState? {
            if (pos <= 0) return null
            return states[pos - 1]
        }
        fun redo(): EditState? {
            if (pos >= states.size - 1) return null
            return states[pos + 1]
        }
    }

    val history = History()
