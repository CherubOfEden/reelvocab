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

class EditorController(initial: TextState) {
    private val undoStack = UndoStack().also { it.reset(initial) }

    var state: TextState = initial
        private set

    val canUndo: Boolean get() = undoStack.canUndo
    val canRedo: Boolean get() = undoStack.canRedo

    fun onUserChange(new: TextState, nowMs: Long): TextState {
        val result = reduceChange(state, new)
        if (result == new) undoStack.recordTyping(result, nowMs) else undoStack.recordCommand(result)
        state = result
        return result
    }

    fun apply(command: (TextState) -> TextState): TextState {
        val result = command(state)
        undoStack.recordCommand(result)
        state = result
        return result
    }

    fun backspace(): TextState? {
        val result = ListCommands.onBackspace(state) ?: return null
        undoStack.recordCommand(result)
        state = result
        return result
    }

    fun undo(): TextState? = undoStack.undo()?.also { state = it }

    fun redo(): TextState? = undoStack.redo()?.also { state = it }

    fun reset(newState: TextState) {
        undoStack.reset(newState)
        state = newState
    }
}
