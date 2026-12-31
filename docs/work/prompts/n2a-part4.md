N2a Part 4 of 5: list behaviour. Create ListCommands.kt and ListCommandsTest.kt in the same folders. Type the code exactly as given, fix only compile errors, no long planning.
BEGIN ListCommands.kt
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
END ListCommands.kt
Tests (exact expected results):
onEnter: ("- a",3,3) gives ("- a\n- ",6,6); ("- ",2,2) gives ("",0,0); ("- abc",4,4) gives ("- ab\n- c",7,7); ("1. a",4,4) gives ("1. a\n2. ",8,8); ("1. a\n2. b",4,4) gives ("1. a\n2. \n3. b",8,8); ("- [x] done",10,10) gives ("- [x] done\n- [ ] ",17,17); ("> hi",4,4) gives ("> hi\n> ",7,7); ("> ",2,2) gives ("",0,0); ("abc",3,3) gives ("abc\n",4,4); ("abcd",1,3) gives ("a\nd",2,2); ("- a",0,0) gives ("\n- a",1,1).
onBackspace: ("- a",2,2) gives ("a",0,0); ("1. a",3,3) gives ("a",0,0); ("- a",3,3) gives null; ("- a",0,2) gives null; ("abc",1,1) gives null.
indent: ("- a",1,1) gives ("  - a",3,3); outdent of that gives ("- a",1,1); ("abc",0,0) is unchanged; outdent of ("- a",1,1) is unchanged.
renumber: ("1. a\n5. b\n9. c",0,0) gives text "1. a\n2. b\n3. c"; a list of 10 items renumbers to "10. " correctly with the cursor kept at the end of its line.
Commit, push, wait for CI green, report in 4 lines, then STOP and say "Part 4 applied. Waiting for Part 5."
