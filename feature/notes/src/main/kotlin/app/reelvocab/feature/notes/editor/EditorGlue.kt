package app.reelvocab.feature.notes.editor

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

fun TextFieldValue.toState(): TextState = TextState(text, selection.start, selection.end)

fun TextState.toValue(): TextFieldValue = TextFieldValue(text, TextRange(selStart, selEnd))

/** If the user typed exactly one newline at the cursor, let the list rules decide. */
internal fun reduceChange(old: TextState, new: TextState): TextState {
    val typedNewline = new.text.length == old.text.length - (old.hi - old.lo) + 1 &&
        new.selStart == new.selEnd &&
        new.selStart > 0 &&
        new.text[new.selStart - 1] == '\n' &&
        new.text.substring(0, new.selStart - 1) == old.text.substring(0, old.lo) &&
        new.text.substring(new.selStart) == old.text.substring(old.hi)
    return if (typedNewline) ListCommands.onEnter(old) else new
}

private val sizeOpenRe = Regex("\\{size:\\d{1,2}\\}")

private fun insideSizeTag(prefix: String, suffix: String): Boolean {
    val lastOpen = sizeOpenRe.findAll(prefix).lastOrNull() ?: return false
    if (prefix.indexOf("{/size}", lastOpen.range.last + 1) >= 0) return false
    val closeIdx = suffix.indexOf("{/size}")
    if (closeIdx < 0) return false
    val nextOpenIdx = suffix.indexOf("{size:")
    return nextOpenIdx < 0 || closeIdx < nextOpenIdx
}

private fun wrapPendingInsertion(old: TextState, new: TextState, size: Int): TextState? {
    if (new.selStart != new.selEnd) return null
    val oldLo = old.lo.coerceIn(0, old.text.length)
    val oldHi = old.hi.coerceIn(oldLo, old.text.length)
    val prefix = old.text.substring(0, oldLo)
    val suffix = old.text.substring(oldHi)
    if (new.text.length <= prefix.length + suffix.length) return null
    if (!new.text.startsWith(prefix) || !new.text.endsWith(suffix)) return null
    val inserted = new.text.substring(prefix.length, new.text.length - suffix.length)
    if (inserted.isEmpty()) return null
    if (new.selStart != prefix.length + inserted.length) return null
    if (insideSizeTag(prefix, suffix)) return new
    val clamped = size.coerceIn(10, 48)
    val open = "{size:$clamped}"
    val close = "{/size}"
    val cursor = prefix.length + open.length + inserted.length
    return TextState(prefix + open + inserted + close + suffix, cursor, cursor)
}

class EditorController(initial: TextState) {
    private val undoStack = UndoStack().also { it.reset(initial) }

    var state: TextState = initial
        private set

    var pendingSize: Int? = null
        private set

    val canUndo: Boolean get() = undoStack.canUndo
    val canRedo: Boolean get() = undoStack.canRedo

    fun setPendingSize(size: Int?) {
        pendingSize = size?.coerceIn(10, 48)
    }

    fun onUserChange(new: TextState, nowMs: Long): TextState {
        val reduced = reduceChange(state, new)
        val pending = pendingSize
        val wrapped = if (pending != null && reduced == new) {
            wrapPendingInsertion(state, new, pending)
        } else {
            null
        }
        pendingSize = null
        val result = wrapped ?: reduced
        if (result == new) undoStack.recordTyping(result, nowMs) else undoStack.recordCommand(result)
        state = result
        return result
    }

    fun apply(command: (TextState) -> TextState): TextState {
        val result = command(state)
        pendingSize = null
        undoStack.recordCommand(result)
        state = result
        return result
    }

    fun backspace(): TextState? {
        val result = ListCommands.onBackspace(state) ?: return null
        pendingSize = null
        undoStack.recordCommand(result)
        state = result
        return result
    }

    fun undo(): TextState? = undoStack.undo()?.also {
        pendingSize = null
        state = it
    }

    fun redo(): TextState? = undoStack.redo()?.also {
        pendingSize = null
        state = it
    }

    fun reset(newState: TextState) {
        undoStack.reset(newState)
        pendingSize = null
        state = newState
    }
}
