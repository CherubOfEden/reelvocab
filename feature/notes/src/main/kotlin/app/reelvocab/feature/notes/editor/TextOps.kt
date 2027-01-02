package app.reelvocab.feature.notes.editor

data class TextState(val text: String, val selStart: Int, val selEnd: Int) {
    val lo: Int get() = minOf(selStart, selEnd)
    val hi: Int get() = maxOf(selStart, selEnd)
}

data class LinePrefix(val indent: Int, val kind: MdKind?, val markerLen: Int)

private val numberedPrefixRe = Regex("^\\d{1,3}\\. ")

fun linePrefix(line: String): LinePrefix {
    val indent = line.length - line.trimStart(' ').length
    val rest = line.substring(indent)
    return when {
        indent == 0 && rest.startsWith("###### ") -> LinePrefix(indent, MdKind.H6, 7)
        indent == 0 && rest.startsWith("##### ") -> LinePrefix(indent, MdKind.H5, 6)
        indent == 0 && rest.startsWith("#### ") -> LinePrefix(indent, MdKind.H4, 5)
        indent == 0 && rest.startsWith("### ") -> LinePrefix(indent, MdKind.H3, 4)
        indent == 0 && rest.startsWith("## ") -> LinePrefix(indent, MdKind.H2, 3)
        indent == 0 && rest.startsWith("# ") -> LinePrefix(indent, MdKind.H1, 2)
        indent == 0 && rest.startsWith("> ") -> LinePrefix(indent, MdKind.QUOTE, 2)
        rest.startsWith("- [ ] ") -> LinePrefix(indent, MdKind.CHECK_OPEN, 6)
        rest.startsWith("- [x] ") || rest.startsWith("- [X] ") -> LinePrefix(indent, MdKind.CHECK_DONE, 6)
        rest.startsWith("- ") || rest.startsWith("* ") -> LinePrefix(indent, MdKind.BULLET, 2)
        else -> {
            val m = numberedPrefixRe.find(rest)
            if (m != null) LinePrefix(indent, MdKind.NUMBERED, m.value.length) else LinePrefix(indent, null, 0)
        }
    }
}

internal fun lineStart(text: String, pos: Int): Int = text.lastIndexOf('\n', pos - 1) + 1

internal fun lineEnd(text: String, pos: Int): Int {
    val i = text.indexOf('\n', pos)
    return if (i < 0) text.length else i
}

internal fun effectiveHi(s: TextState): Int =
    if (s.hi > s.lo && s.text[s.hi - 1] == '\n') s.hi - 1 else s.hi

internal fun transformRange(s: TextState, a: Int, b: Int, f: (String, Int) -> String): TextState {
    val lines = s.text.substring(a, b).split("\n")
    val newLines = lines.mapIndexed { i, l -> f(l, i) }
    fun mapPos(pos: Int): Int {
        if (pos < a) return pos
        if (pos > b) return pos + (newLines.sumOf { it.length } - lines.sumOf { it.length })
        var offOld = a
        var offNew = a
        for (i in lines.indices) {
            val endOld = offOld + lines[i].length
            if (pos <= endOld) {
                val fromEnd = endOld - pos
                return offNew + (newLines[i].length - fromEnd).coerceAtLeast(0)
            }
            offOld = endOld + 1
            offNew += newLines[i].length + 1
        }
        return offNew
    }
    val newText = s.text.substring(0, a) + newLines.joinToString("\n") + s.text.substring(b)
    return TextState(newText, mapPos(s.selStart), mapPos(s.selEnd))
}

internal fun transformLines(s: TextState, f: (String, Int) -> String): TextState =
    transformRange(s, lineStart(s.text, s.lo), lineEnd(s.text, effectiveHi(s)), f)
