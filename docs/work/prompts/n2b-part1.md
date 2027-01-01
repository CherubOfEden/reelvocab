N2b Part 1 of 4: glue and live styling. Branch feature/notes-editor-ui. Create two files in feature/notes/src/main/kotlin/app/reelvocab/feature/notes/editor/ and two test files in the matching test folder. Type the code exactly as given, fix only compile errors. No long planning. If a test disagrees with the code, show me expected versus actual BEFORE changing anything.

BEGIN EditorGlue.kt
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
END EditorGlue.kt

BEGIN MarkdownTransformation.kt
package app.reelvocab.feature.notes.editor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

@Immutable
class MarkdownTheme(
    val text: Color,
    val secondary: Color,
    val marker: Color,
    val accent: Color,
    val codeBackground: Color,
    val highlightBackground: Color,
) {
    fun styleFor(kind: MdKind): SpanStyle? = when (kind) {
        MdKind.H1 -> SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
        MdKind.H2 -> SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)
        MdKind.H3 -> SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        MdKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        MdKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        MdKind.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        MdKind.HIGHLIGHT -> SpanStyle(background = highlightBackground)
        MdKind.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)
        MdKind.QUOTE -> SpanStyle(fontStyle = FontStyle.Italic, color = secondary)
        MdKind.CHECK_DONE -> SpanStyle(color = secondary, textDecoration = TextDecoration.LineThrough)
        MdKind.LINK -> SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
        MdKind.DIVIDER, MdKind.MARKER -> SpanStyle(color = marker)
        MdKind.BULLET, MdKind.NUMBERED, MdKind.CHECK_OPEN -> null
    }
}

class MarkdownTransformation(private val theme: MarkdownTheme) : VisualTransformation {
    private var lastText: String? = null
    private var lastResult: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val cached = lastResult
        if (cached != null && lastText == text.text) return cached
        val spans = MarkdownStyler.style(text.text)
        val styled = buildAnnotatedString {
            append(text.text)
            for (s in spans) {
                val style = theme.styleFor(s.kind) ?: continue
                val a = s.start.coerceIn(0, text.length)
                val b = s.end.coerceIn(a, text.length)
                if (b > a) addStyle(style, a, b)
            }
        }
        val result = TransformedText(styled, OffsetMapping.Identity)
        lastText = text.text
        lastResult = result
        return result
    }
}
END MarkdownTransformation.kt

Tests, EditorGlueTest.kt (exact expectations):
- reduceChange(TextState("- a",3,3), TextState("- a\n",4,4)) equals TextState("- a\n- ",6,6)
- reduceChange(TextState("abc",3,3), TextState("abcd",4,4)) equals TextState("abcd",4,4)
- reduceChange(TextState("abc",1,2), TextState("a\nc",2,2)) equals TextState("a\nc",2,2)
- reduceChange(TextState("ab",2,2), TextState("abxy",4,4)) equals TextState("abxy",4,4) (a paste is never treated as Enter)
- Controller from TextState("",0,0): onUserChange(TextState("- ",2,2), 0), onUserChange(TextState("- a",3,3), 100), onUserChange(TextState("- a\n",4,4), 200) gives state ("- a\n- ",6,6); then undo() returns ("- a",3,3); the next undo() returns ("- ",2,2); the next returns ("",0,0); the next returns null; then redo() returns ("- ",2,2).
- Controller apply { EditCommands.toggleInline(it, EditCommands.BOLD) } on ("hi",0,2) gives ("**hi**",2,4); undo returns ("hi",0,2).
- Controller backspace() on ("- a",2,2) returns ("a",0,0); on ("abc",1,1) returns null.
MarkdownTransformationTest.kt:
- filter(AnnotatedString("# Hi")) returns text "# Hi"; its spanStyles include one whose item.fontSize is 28.sp over (0,4) and one whose item.color equals theme.marker over (0,2) (build a theme with distinct test colours).
- offsetMapping.originalToTransformed(3) equals 3 and transformedToOriginal(3) equals 3.
- calling filter twice with the same text returns the same TransformedText instance.
- 250,000 characters of "word " finishes under one second.
Commit, push, wait for CI green, report in 5 lines. Do NOT merge. Then STOP and say "Part 1 applied. Waiting for Part 2."
