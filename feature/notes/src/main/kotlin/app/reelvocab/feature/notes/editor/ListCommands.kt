package app.reelvocab.feature.notes.editor

object ListCommands {
    private val listKinds = setOf(
        MdKind.BULLET, MdKind.NUMBERED, MdKind.CHECK_OPEN, MdKind.CHECK_DONE, MdKind.QUOTE,
    )

    private fun insertAt(s: TextState, str: String): TextState {
        val c = s.lo
        return TextState(s.text.substring(0, c) + str + s.text.substring(c), c + str.length, c + str.length)
    }

    fun onEnter(state: TextState): TextState {
        var s = state
        if (s.lo != s.hi) {
            s = TextState(s.text.substring(0, s.lo) + s.text.substring(s.hi), s.lo, s.lo)
        }
        val t = s.text
        val c = s.lo
        val ls = lineStart(t, c)
        val le = lineEnd(t, c)
        val line = t.substring(ls, le)
        val p = linePrefix(line)
        val kind = p.kind
        if (kind == null || kind !in listKinds) return insertAt(s, "\n")
        val markerEnd = ls + p.indent + p.markerLen
        val content = line.substring(p.indent + p.markerLen)
        if (content.isBlank()) {
            return TextState(t.substring(0, ls) + t.substring(le), ls, ls)
        }
        if (c < markerEnd) return insertAt(s, "\n")
        val indent = " ".repeat(p.indent)
        val next = when (kind) {
            MdKind.BULLET -> indent + line.substring(p.indent, p.indent + p.markerLen)
            MdKind.NUMBERED -> {
                val n = line.substring(p.indent, p.indent + p.markerLen - 2).toIntOrNull() ?: 0
                indent + "${n + 1}. "
            }
            MdKind.CHECK_OPEN, MdKind.CHECK_DONE -> indent + "- [ ] "
            else -> "> "
        }
        val nt = t.substring(0, c) + "\n" + next + t.substring(c)
        val ns = TextState(nt, c + 1 + next.length, c + 1 + next.length)
        return if (kind == MdKind.NUMBERED) renumber(ns) else ns
    }

    fun onBackspace(state: TextState): TextState? {
        if (state.lo != state.hi) return null
        val t = state.text
        val c = state.lo
        val ls = lineStart(t, c)
        val le = lineEnd(t, c)
        val p = linePrefix(t.substring(ls, le))
        val kind = p.kind
        if (kind == null || kind !in listKinds) return null
        if (c != ls + p.indent + p.markerLen) return null
        val nt = t.substring(0, ls + p.indent) + t.substring(ls + p.indent + p.markerLen)
        val ns = TextState(nt, ls + p.indent, ls + p.indent)
        return if (kind == MdKind.NUMBERED) renumber(ns) else ns
    }

    fun indent(s: TextState): TextState = shift(s, true)
    fun outdent(s: TextState): TextState = shift(s, false)

    private fun shift(s: TextState, deeper: Boolean): TextState {
        val r = transformLines(s) { line, _ ->
            val p = linePrefix(line)
            val k = p.kind
            if (k == null || k !in listKinds || k == MdKind.QUOTE) {
                line
            } else if (deeper) {
                "  $line"
            } else {
                line.substring(minOf(2, p.indent))
            }
        }
        return renumber(r)
    }

    fun renumber(s: TextState): TextState {
        val text = s.text
        val ls = lineStart(text, s.hi)
        val cur = linePrefix(text.substring(ls, lineEnd(text, s.hi)))
        if (cur.kind != MdKind.NUMBERED) return s
        val indent = cur.indent
        var a = ls
        while (a > 0) {
            val prevStart = lineStart(text, a - 1)
            val p = linePrefix(text.substring(prevStart, a - 1))
            if (p.kind == MdKind.NUMBERED && p.indent == indent) a = prevStart else break
        }
        var b = lineEnd(text, ls)
        while (b < text.length) {
            val nextEnd = lineEnd(text, b + 1)
            val p = linePrefix(text.substring(b + 1, nextEnd))
            if (p.kind == MdKind.NUMBERED && p.indent == indent) b = nextEnd else break
        }
        var n = 0
        return transformRange(s, a, b) { line, _ ->
            n++
            val p = linePrefix(line)
            " ".repeat(p.indent) + "$n. " + line.substring(p.indent + p.markerLen)
        }
    }
}
