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
        val kinds = listOf(MdKind.H1, MdKind.H2, MdKind.H3, MdKind.H4, MdKind.H5, MdKind.H6)
        val target = if (level in 1..6) kinds[level - 1] else null
        val lines = linesOf(s)
        val nonBlank = lines.filter { it.isNotBlank() }
        val allTarget = target != null && nonBlank.isNotEmpty() && nonBlank.all { linePrefix(it).kind == target }
        return transformLines(s) { line, _ ->
            val p = linePrefix(line)
            val isHeading = p.kind in kinds
            when {
                line.isBlank() && lines.size > 1 -> line
                allTarget -> line.substring(p.markerLen)
                target == null -> if (isHeading) line.substring(p.markerLen) else line
                else -> {
                    val content = if (isHeading) line.substring(p.indent + p.markerLen) else if (p.kind != null) line.substring(p.indent + p.markerLen) else line.substring(p.indent)
                    "#".repeat(level) + " " + content
                }
            }
        }
    }

    fun applySize(s: TextState, size: Int): TextState {
        val clamped = size.coerceIn(10, 48)
        val t = s.text
        var lo = s.lo
        var hi = s.hi
        while (lo < hi && t[lo] == ' ') lo++
        while (hi > lo && t[hi - 1] == ' ') hi--
        if (lo == hi) return s
        val selected = t.substring(lo, hi)
        val before = t.substring(0, lo)
        val after = t.substring(hi)
        val openTag = "{size:$clamped}"
        val closeTag = "{/size}"
        val wrapped = Regex("^\\{size:\\d{1,2}\\}(.*)\\{/size\\}$", RegexOption.DOT_MATCHES_ALL).matchEntire(selected)
        if (wrapped != null) {
            val replacement = openTag + wrapped.groupValues[1] + closeTag
            return TextState(before + replacement + after, lo, lo + replacement.length)
        }
        val outsideOpen = Regex("\\{size:\\d{1,2}\\}$").find(before)
        if (outsideOpen != null && after.startsWith(closeTag)) {
            val start = outsideOpen.range.first
            val shift = openTag.length - outsideOpen.value.length
            val newText = t.substring(0, start) + openTag + t.substring(lo)
            return TextState(newText, lo + shift, hi + shift)
        }
        val replacement = openTag + selected + closeTag
        return TextState(before + replacement + after, lo + openTag.length, lo + openTag.length + selected.length)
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
                val content = if (p.kind != null) line.substring(p.indent + p.markerLen) else line.substring(p.indent)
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
