package app.reelvocab.feature.media.editor2.model

sealed interface Selection {
    object None : Selection
    data class ClipAt(val index: Int) : Selection
    data class TextOf(val id: String) : Selection
}

data class Project(
    val sourceUri: String,
    val sourceDurationMs: Long,
    val displayedW: Int,
    val displayedH: Int,
    val clips: List<Clip>,
    val texts: List<TextItem>,
    val crop: CropRect? = null,
    val selection: Selection = Selection.None,
) {
    val timelineDurationMs: Long
        get() = clips.sumOf { it.durationMs }
}

data class CropRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val aspect: Float get() = width / height

    val isFull: Boolean
        get() = left <= 0f && top <= 0f && right >= 1f && bottom >= 1f

    fun normalized(): CropRect = CropRect(
        left = left.coerceIn(0f, 1f),
        top = top.coerceIn(0f, 1f),
        right = right.coerceIn(0f, 1f),
        bottom = bottom.coerceIn(0f, 1f),
    )

    companion object {
        val Full = CropRect(0f, 0f, 1f, 1f)
    }
}

data class History(
    val past: List<Project> = emptyList(),
    val present: Project,
    val future: List<Project> = emptyList(),
) {
    fun push(newPresent: Project): History {
        if (newPresent == present) return this
        val newPast = (past + present).takeLast(50)
        return History(newPast, newPresent, emptyList())
    }

    fun undo(): History {
        if (past.isEmpty()) return this
        val previous = past.last()
        val newPast = past.dropLast(1)
        val newFuture = listOf(present) + future
        return History(newPast, previous, newFuture)
    }

    fun redo(): History {
        if (future.isEmpty()) return this
        val next = future.first()
        val newFuture = future.drop(1)
        val newPast = (past + present).takeLast(50)
        return History(newPast, next, newFuture)
    }
}
