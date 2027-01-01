N2a Part 3 of 5: formatting commands. Branch feature/notes-editor. Create three files in feature/notes/src/main/kotlin/app/reelvocab/feature/notes/editor/: TextOps.kt, EditCommands.kt, and a test file EditCommandsTest.kt (JVM). Type the code exactly as given, fix only compile errors, do not redesign, do not plan at length.
BEGIN TextOps.kt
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
END TextOps.kt
BEGIN EditCommands.kt
package app.reelvocab.feature.notes.editor

object EditCommands {
    const val BOLD = "**"
    const val ITALIC = "*"
    const val STRIKE = "~~"
    const val HIGHLIGHT = "=="
    const val CODE = "`"

    private fun isWrapped(str: String, marker: String): Boolean {
        val m = marker.length
        if (str.length < 2 * m || !str.startsWith(marker) || !str.endsWith(marker)) return false
        return !(marker == "*" && (str.startsWith("**") || str.endsWith("**")))
    }

    fun toggleInline(s: TextState, marker: String): TextState {
        val t = s.text
        val m = marker.length
        var lo = s.lo
        var hi = s.hi
        while (lo < hi && t[lo] == ' ') lo++
        while (hi > lo && t[hi - 1] == ' ') hi--
        if (lo == hi) {
            val c = s.lo
            return TextState(t.substring(0, c) + marker + marker + t.substring(c), c + m, c + m)
        }
        val before = t.substring(0, lo)
        val after = t.substring(hi)
        val selected = t.substring(lo, hi)
        val outside = before.endsWith(marker) && after.startsWith(marker) &&
            !(marker == "*" && (before.endsWith("**") || after.startsWith("**")))
        if (outside) {
            return TextState(before.dropLast(m) + selected + after.drop(m), lo - m, hi - m)
        }
        if (isWrapped(selected, marker)) {
            return TextState(before + selected.substring(m, selected.length - m) + after, lo, hi - 2 * m)
        }
        return TextState(before + marker + selected + marker + after, lo + m, hi + m)
    }

    private fun linesOf(s: TextState): List<String> {
        val a = lineStart(s.text, s.lo)
        val b = lineEnd(s.text, effectiveHi(s))
        return s.text.substring(a, b).split("\n")
    }

    fun setHeading(s: TextState, level: Int): TextState {
        val kinds = listOf(MdKind.H1, MdKind.H2, MdKind.H3)
        val target = if (level in 1..3) kinds[level - 1] else null
        val lines = linesOf(s)
        val nonBlank = lines.filter { it.isNotBlank() }
        val allTarget = target != null && nonBlank.isNotEmpty() && nonBlank.all { linePrefix(it).kind == target }
        return transformLines(s) { line, _ ->
            val p = linePrefix(line)
            val isHeading = p.kind == MdKind.H1 || p.kind == MdKind.H2 || p.kind == MdKind.H3
            when {
                line.isBlank() && lines.size > 1 -> line
                allTarget -> line.substring(p.markerLen)
                target == null -> if (isHeading) line.substring(p.markerLen) else line
                else -> "#".repeat(level) + " " + line.substring(p.indent + p.markerLen)
            }
        }
    }

    private fun toggleBlock(s: TextState, isTarget: (MdKind?) -> Boolean, marker: (Int) -> String): TextState {
        val lines = linesOf(s)
        val skipBlank = lines.size > 1
        val relevant = lines.filter { !(skipBlank && it.isBlank()) }
        val allTarget = relevant.isNotEmpty() && relevant.all { it.isNotBlank() && isTarget(linePrefix(it).kind) }
        var n = 0
        return transformLines(s) { line, _ ->
            if (skipBlank && line.isBlank()) {
                line
            } else {
                val p = linePrefix(line)
                val indent = " ".repeat(p.indent)
                val content = line.substring(p.indent + p.markerLen)
                if (allTarget) {
                    indent + content
                } else {
                    n++
                    indent + marker(n) + content
                }
            }
        }
    }

    fun toggleBullet(s: TextState) = toggleBlock(s, { it == MdKind.BULLET }) { "- " }
    fun toggleNumbered(s: TextState) = toggleBlock(s, { it == MdKind.NUMBERED }) { n -> "$n. " }
    fun toggleChecklist(s: TextState) =
        toggleBlock(s, { it == MdKind.CHECK_OPEN || it == MdKind.CHECK_DONE }) { "- [ ] " }
    fun toggleQuote(s: TextState) = toggleBlock(s, { it == MdKind.QUOTE }) { "> " }

    fun insertDivider(s: TextState): TextState {
        val le = lineEnd(s.text, s.hi)
        val nt = s.text.substring(0, le) + "\n---\n" + s.text.substring(le)
        return TextState(nt, le + 5, le + 5)
    }
}
END EditCommands.kt
Tests (TextState(text, selStart, selEnd); write each as a JVM test with exactly these expected results):
toggleInline: ("hello",0,5) BOLD gives ("**hello**",2,7); ("**hello**",2,7) BOLD gives ("hello",0,5); ("hello",0,0) BOLD gives ("****hello",2,2); ("say hi there",4,6) ITALIC gives ("say *hi* there",5,7); ("**x**",2,3) ITALIC gives ("***x***",3,4); (" a ",0,3) BOLD gives (" **a** ",3,4); ("**a**",0,5) BOLD gives ("a",0,1); STRIKE ("x",0,1) gives ("~~x~~",2,3); HIGHLIGHT and CODE wrap and unwrap the same way.
setHeading: ("hello",0,0) level 1 gives ("# hello",2,2); ("# hello",3,3) level 1 gives ("hello",1,1); ("# hello",0,0) level 2 gives text "## hello"; ("- item",0,0) level 1 gives text "# item"; ("## x",0,0) level 0 gives text "x"; ("a\nb",0,3) level 2 gives text "## a\n## b".
toggleBullet: ("a",0,1) gives text "- a" with selection (2,3), and toggling that result again gives text "a"; ("1. a",0,4) gives "- a"; ("a\n\nb",0,4) gives "- a\n\n- b"; ("",0,0) gives ("- ",2,2).
toggleNumbered: ("a\nb",0,3) gives text "1. a\n2. b" with selection (3,9); toggling that result again gives text "a\nb".
toggleChecklist: ("- [x] a",0,7) gives text "a"; ("a",0,1) gives text "- [ ] a". toggleQuote: ("a",0,1) gives text "> a".
insertDivider: ("abc",1,1) gives ("abc\n---\n",8,8).
Commit, push, wait for CI green, report in 4 lines, then STOP and say "Part 3 applied. Waiting for Part 4."
