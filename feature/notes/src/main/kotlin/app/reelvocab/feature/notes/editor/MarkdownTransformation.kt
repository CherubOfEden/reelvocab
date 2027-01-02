package app.reelvocab.feature.notes.editor

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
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
        MdKind.H1 -> SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
        MdKind.H2 -> SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        MdKind.H3 -> SpanStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
        MdKind.H4 -> SpanStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        MdKind.H5 -> SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        MdKind.H6 -> SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        MdKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        MdKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        MdKind.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        MdKind.HIGHLIGHT -> SpanStyle(background = highlightBackground)
        MdKind.CODE -> SpanStyle(background = codeBackground, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        MdKind.QUOTE -> SpanStyle(fontStyle = FontStyle.Italic, color = secondary)
        MdKind.CHECK_DONE -> SpanStyle(color = secondary, textDecoration = TextDecoration.LineThrough)
        MdKind.LINK -> SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
        MdKind.DIVIDER, MdKind.MARKER -> SpanStyle(color = marker)
        MdKind.BULLET, MdKind.NUMBERED, MdKind.CHECK_OPEN, MdKind.SIZE, MdKind.COLOR_FG, MdKind.COLOR_BG -> null
    }
}

class MarkdownTransformation(private val theme: MarkdownTheme) : VisualTransformation {
    private var lastText: String? = null
    private var lastResult: TransformedText? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val src = text.text
        val cached = lastResult
        if (cached != null && lastText == src) return cached

        val spans = MarkdownStyler.style(src)
        val markers = spans.filter { it.kind == MdKind.MARKER }.sortedBy { it.start }
        val ranges = spans.filter { it.kind != MdKind.MARKER }

        val markerByStart = markers.associateBy { it.start }

        val sb = StringBuilder()
        val origToTrans = IntArray(src.length + 1)
        var i = 0
        while (i < src.length) {
            val m = markerByStart[i]
            if (m != null) {
                origToTrans[i] = sb.length
                for (j in i + 1 until m.end) {
                    origToTrans[j] = sb.length
                }
                val containing = ranges.filter { it.start <= i && m.end <= it.end }.minByOrNull { it.end - it.start }
                val repl = when (containing?.kind) {
                    MdKind.CHECK_OPEN -> "☐ "
                    MdKind.CHECK_DONE -> "☑ "
                    MdKind.BULLET -> "• "
                    MdKind.NUMBERED -> src.substring(i, m.end)
                    null -> src.substring(i, m.end)
                    else -> ""
                }
                sb.append(repl)
                i = m.end
            } else {
                origToTrans[i] = sb.length
                sb.append(src[i])
                i++
            }
        }
        origToTrans[src.length] = sb.length

        val displayLen = sb.length

        val transToOrig = IntArray(displayLen + 1)
        var o = 0
        for (p in 0..displayLen) {
            while (o <= src.length && origToTrans[o] < p) o++
            transToOrig[p] = if (o <= src.length) o else src.length
        }

        val display = buildAnnotatedString {
            append(sb.toString())
            for (r in ranges) {
                val style = when (r.kind) {
                    MdKind.SIZE -> r.sizeSp?.let { SpanStyle(fontSize = it.sp) }
                    MdKind.COLOR_FG -> r.colorArgb?.let { SpanStyle(color = Color(it)) }
                    MdKind.COLOR_BG -> r.colorArgb?.let { SpanStyle(background = Color(it)) }
                    else -> theme.styleFor(r.kind)
                } ?: continue
                val a = origToTrans[r.start.coerceIn(0, src.length)]
                val b = origToTrans[r.end.coerceIn(0, src.length)]
                if (b > a) addStyle(style, a, b)
            }
        }

        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = origToTrans[offset.coerceIn(0, src.length)]
            override fun transformedToOriginal(offset: Int): Int = transToOrig[offset.coerceIn(0, displayLen)]
        }

        val result = TransformedText(display, offsetMapping)
        lastText = src
        lastResult = result
        return result
    }
}
