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
