package app.reelvocab.feature.notes.editor

class UndoStack(private val limit: Int = 200, private val coalesceMs: Long = 800) {
    private val undoList = ArrayDeque<TextState>()
    private val redoList = ArrayDeque<TextState>()
    private var current: TextState? = null
    private var lastTypedAt = 0L
    private var lastWasTyping = false
    private var lastCharBoundary = false

    val canUndo: Boolean get() = undoList.isNotEmpty()
    val canRedo: Boolean get() = redoList.isNotEmpty()

    fun reset(initial: TextState) {
        undoList.clear()
        redoList.clear()
        current = initial
        lastWasTyping = false
        lastCharBoundary = false
    }

    fun recordTyping(new: TextState, nowMs: Long) {
        val cur = current
        if (cur == null) {
            current = new
            return
        }
        if (new.text == cur.text) {
            current = new
            return
        }
        val gap = nowMs - lastTypedAt
        if (!lastWasTyping || gap > coalesceMs || lastCharBoundary) pushUndo(cur)
        redoList.clear()
        current = new
        lastWasTyping = true
        lastTypedAt = nowMs
        lastCharBoundary = typedBoundary(cur, new)
    }

    fun recordCommand(new: TextState) {
        val cur = current
        if (cur == null) {
            current = new
            return
        }
        if (new.text == cur.text) {
            current = new
            return
        }
        pushUndo(cur)
        redoList.clear()
        current = new
        lastWasTyping = false
        lastCharBoundary = false
    }

    fun undo(): TextState? {
        val prev = undoList.removeLastOrNull() ?: return null
        current?.let { redoList.addLast(it) }
        current = prev
        lastWasTyping = false
        return prev
    }

    fun redo(): TextState? {
        val next = redoList.removeLastOrNull() ?: return null
        current?.let { undoList.addLast(it) }
        current = next
        lastWasTyping = false
        return next
    }

    private fun pushUndo(s: TextState) {
        undoList.addLast(s)
        while (undoList.size > limit) undoList.removeFirst()
    }

    private fun typedBoundary(old: TextState, new: TextState): Boolean {
        if (new.text.length <= old.text.length) return false
        val i = new.selEnd - 1
        if (i < 0 || i >= new.text.length) return false
        val ch = new.text[i]
        return ch == ' ' || ch == '\n'
    }
}
