package app.reelvocab.feature.media

data class Clip(
    val srcStartMs: Int,
    val srcEndMs: Int,
) {
    init {
        require(srcEndMs > srcStartMs) { "clip end must be after start" }
    }
    val durationMs: Int get() = srcEndMs - srcStartMs
}

data class EditState(
    val clips: List<Clip> = emptyList(),
) {
    init {
        require(clips.indices.isEmpty() || clips.sorted { a, b -> a.srcStartMs compareTo b.srcStartMs }.windows(2).all { pair -> pair[0].srcEndMs <= pair[1].srcStartMs }) {
            "clips must be in chronological order and non-overlapping"
        }
    }

    val durationMs: Int
        get() = clips.fold(0) { acc, clip -> acc + clip.durationMs }
}
