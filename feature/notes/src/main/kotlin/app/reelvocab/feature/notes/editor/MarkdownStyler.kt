package app.reelvocab.feature.notes.editor

enum class MdKind {
    H1, H2, H3, BOLD, ITALIC, STRIKE, HIGHLIGHT, CODE, QUOTE, BULLET, NUMBERED,
    CHECK_OPEN, CHECK_DONE, DIVIDER, LINK, MARKER,
}

data class MdSpan(val start: Int, val end: Int, val kind: MdKind)

object MarkdownStyler {
    const val BLOCK_ONLY_LIMIT = 60_000
    private const val MAX_INLINE_LINE = 2_000
    private val numberedRe = Regex("^\\d{1,3}\\. ")

    fun style(text: String): List<MdSpan> {
        val out = ArrayList<MdSpan>()
        val blockOnly = text.length > BLOCK_ONLY_LIMIT
        var inFence = false
        var pos = 0
        while (true) {
            val found = text.indexOf('\n', pos)
            val nl = if (found < 0) text.length else found
            val line = text.substring(pos, nl)
            if (line.trimStart().startsWith("```")) {
                out += MdSpan(pos, nl, MdKind.CODE)
                inFence = !inFence
            } else if (inFence) {
                out += MdSpan(pos, nl, MdKind.CODE)
            } else {
                styleLine(line, pos, blockOnly, out)
            }
            if (nl >= text.length) break
            pos = nl + 1
        }
        return out
    }

    private fun styleLine(line: String, base: Int, blockOnly: Boolean, out: MutableList<MdSpan>) {
        val indent = line.length - line.trimStart(' ').length
        val rest = line.substring(indent)
        var kindVar: MdKind? = null
        var prefix = 0
        when {
            indent == 0 && rest.startsWith("### ") -> { kindVar = MdKind.H3; prefix = 4 }
            indent == 0 && rest.startsWith("## ") -> { kindVar = MdKind.H2; prefix = 3 }
            indent == 0 && rest.startsWith("# ") -> { kindVar = MdKind.H1; prefix = 2 }
            indent == 0 && rest.startsWith("> ") -> { kindVar = MdKind.QUOTE; prefix = 2 }
            indent == 0 && (rest == "---" || rest == "***" || rest == "___") -> {
                kindVar = MdKind.DIVIDER; prefix = rest.length
            }
            rest.startsWith("- [ ] ") -> { kindVar = MdKind.CHECK_OPEN; prefix = 6 }
            rest.startsWith("- [x] ") || rest.startsWith("- [X] ") -> { kindVar = MdKind.CHECK_DONE; prefix = 6 }
            rest.startsWith("- ") || rest.startsWith("* ") -> { kindVar = MdKind.BULLET; prefix = 2 }
            else -> {
                val m = numberedRe.find(rest)
                if (m != null) { kindVar = MdKind.NUMBERED; prefix = m.value.length }
            }
        }
        val kind = kindVar
        if (kind != null) {
            out += MdSpan(base, base + line.length, kind)
            out += MdSpan(base, base + indent + prefix, MdKind.MARKER)
        }
        if (!blockOnly && kind != MdKind.DIVIDER && line.length <= MAX_INLINE_LINE) {
            Inline.style(line, indent + prefix, base, out)
        }
    }
}

internal object Inline {
    fun style(line: String, from: Int, base: Int, out: MutableList<MdSpan>) {}
}
