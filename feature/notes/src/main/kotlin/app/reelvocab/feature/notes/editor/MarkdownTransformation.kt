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
        MdKind.H1 -> SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold)
        MdKind.H2 -> SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold)
        MdKind.H3 -> SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        MdKind.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        MdKind.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
        MdKind.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        MdKind.HIGHLIGHT -> SpanStyle(background = highlightBackground)
        MdKind.CODE -> SpanStyle(background = codeBackground, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
        MdKind.QUOTE -> SpanStyle(fontStyle = FontStyle.Italic, color = secondary)
        MdKind.CHECK_DONE -> SpanStyle(color = secondary, textDecoration = TextDecoration.LineThrough)
        MdKind.LINK -> SpanStyle(color = accent, textDecoration = TextDecoration.Underline)
        MdKind.DIVIDER, MdKind.MARKER -> SpanStyle(color = marker)
        MdKind.BULLET -> null
        MdKind.NUMBERED -> null
        MdKind.CHECK_OPEN -> null
    }
}

class MarkdownTransformation(private val theme: MarkdownTheme) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val spans = MarkdownStyler.style(text.text)
        val bulletSpans = spans.filter { it.kind == MdKind.BULLET || it.kind == MdKind.NUMBERED || it.kind == MdKind.CHECK_OPEN || it.kind == MdKind.CHECK_DONE }
        
        val transformed = buildAnnotatedString {
            var skipUntil = 0
            for ((idx, char) in text.text.withIndex()) {
                if (idx < skipUntil) continue
                
                val isBulletLine = bulletSpans.firstOrNull { it.start <= idx && idx < it.end }
                if (isBulletLine != null && idx == isBulletLine.start) {
                    val lineEnd = text.text.indexOf('\n', idx)
                    val actualEnd = if (lineEnd < 0) text.text.length else lineEnd
                    val line = text.text.substring(idx, actualEnd)
                    val prefixLen = line.indexOf(' ')
                    val visibleContent = when {
                        line.startsWith("- [ ] ") -> "\u2022 " + line.substring(6)
                        line.startsWith("- [x] ") || line.startsWith("- [X] ") -> "\u25A1 " + line.substring(6)
                        line.startsWith("- ") || line.startsWith("* ") -> "\u2022 " + line.substring(2)
                        else -> line
                    }
                    append(visibleContent)
                    skipUntil = actualEnd
                    continue
                }
                
                if (char == '#') {
                    val hashCount = text.text.substring(idx).takeWhile { it == '#' }.length
                    val lineStart = text.text.lastIndexOf('\n', idx - 1) + 1
                    val spaceIdx = text.text.indexOf(' ', idx)
                    if (spaceIdx > 0 && idx + 1 < spaceIdx) {
                        val level = (spaceIdx - idx).coerceAtMost(3)
                        val contentStart = spaceIdx + 1
                        val lineEnd = text.text.indexOf('\n', contentStart)
                        val actualEnd = if (lineEnd < 0) text.text.length else lineEnd
                        val content = text.text.substring(contentStart, actualEnd)
                        when (level) {
                            1 -> append("# ").append(content)
                            2 -> append("## ").append(content)
                            3 -> append("### ").append(content)
                            else -> append("# ").append(content)
                        }
                        skipUntil = actualEnd
                        continue
                    }
                }
                
                append(char)
            }
        }
        
        val offsetMapping = createOffsetMapping(text, spans, bulletSpans)
        return TransformedText(transformed, offsetMapping)
    }
    
    private fun createOffsetMapping(original: String, spans: List<MdSpan>, bulletSpans: List<MdSpan>): OffsetMapping {
        val forward = mutableListOf<Pair<Int, Int>>()
        val reverse = mutableListOf<Pair<Int, Int>>()
        
        var transIdx = 0
        for ((origIdx, char) in original.withIndex()) {
            forward.add(Pair(origIdx, transIdx))
            reverse.add(Pair(transIdx, origIdx))
            
            val bulletSpan = bulletSpans.firstOrNull { it.start <= origIdx && origIdx < it.end }
            if (bulletSpan != null && origIdx == bulletSpan.start) {
                when {
                    original.substring(origIdx).startsWith("- [ ] ") -> transIdx += 3
                    original.substring(origIdx).startsWith("- [x] ") || original.substring(origIdx).startsWith("- [X] ") -> transIdx += 5
                    original.substring(origIdx).startsWith("- ") || original.substring(origIdx).startsWith("* ") -> transIdx += 1
                }
            }
            
            transIdx++
            
            val hashSpan = spans.firstOrNull { it.kind == MdKind.H1 && it.start <= origIdx && origIdx < it.end }
            if (hashSpan != null && origIdx == hashSpan.start) {
                val lineEnd = original.indexOf('\n', origIdx)
                val actualEnd = if (lineEnd < 0) original.length else lineEnd
                val line = original.substring(origIdx, actualEnd)
                val spaceIdx = line.indexOf(' ')
                if (spaceIdx > 1) {
                    transIdx += spaceIdx - 1
                }
            }
        }
        
        return OffsetMapping(
            charIndexMapping = { transIdx -> forward.firstOrNull { it.first >= transIdx }?.first ?: original.length },
            originalCharIndexMapping = { origIdx -> transIdx }
        )
    }
}
