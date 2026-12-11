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
        val sorted = clips.sortedBy { it.srcStartMs }
        require(
            clips.indices.isEmpty() || windowsSortedCopies(sorted).all { pair -> pair[0].srcEndMs <= pair[1].srcStartMs },
            "clips must be in chronological order and non-overlapping"
        )
    }

    val durationMs: Int
        get() = clips.fold(0) { acc, clip -> acc + clip.durationMs }
}

private fun <T> windowsSortedCopies(list: List<T>): List<List<T>> {
    val result = mutableListOf<List<T>>()
    var i = 0
    while (i < list.size) {
        result.add(list.slice(i until minOf(i + 2, list.size)))
        i += 2
    }
    return result
}
