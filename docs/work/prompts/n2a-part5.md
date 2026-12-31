N2a Part 5 of 5: undo stack. Create UndoStack.kt and UndoStackTest.kt in the same folders. Type the code exactly as given, fix only compile errors.
BEGIN UndoStack.kt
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
END UndoStack.kt
Tests (exact): with reset(TextState("",0,0)):
(1) recordTyping "h" t=0, "he" t=100, "hel" t=200 (selection at end each time): one undo returns ("",0,0) and the next undo returns null.
(2) "a" t=0, "ab" t=100, "abc" t=1200: undo returns "ab", then undo returns "".
(3) "a" t=0, "ab" t=100, "ab " t=200, "ab c" t=300: undo returns "ab ", then "".
(4) recordTyping "ab", then recordCommand TextState("**ab**",2,4): undo returns "ab", then "".
(5) recordTyping "a", undo returns "", then recordTyping "b" and redo returns null.
(6) undo then redo returns the undone state.
(7) 250 different recordCommand calls: exactly 200 undos succeed and the 201st returns null.
(8) a selection-only change (same text) adds no history.
Commit, push, wait for CI green. Then open a pull request for feature/notes-editor into main and merge it (pure logic, no screens, safe). Report in 5 lines. Then stop and say "Say next for N2b".
