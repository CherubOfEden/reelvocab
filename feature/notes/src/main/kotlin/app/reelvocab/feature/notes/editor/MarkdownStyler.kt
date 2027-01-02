package app.reelvocab.feature.notes.editor

enum class MdKind {
    H1, H2, H3, H4, H5, H6, BOLD, ITALIC, STRIKE, HIGHLIGHT, CODE, SIZE, COLOR_FG, COLOR_BG, QUOTE,
    BULLET, NUMBERED, CHECK_OPEN, CHECK_DONE, DIVIDER, LINK, MARKER,
}

data class MdSpan(
    val start: Int,
    val end: Int,
    val kind: MdKind,
    val sizeSp: Float? = null,
    val colorArgb: Long? = null,
)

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
            indent == 0 && rest.startsWith("###### ") -> { kindVar = MdKind.H6; prefix = 7 }
            indent == 0 && rest.startsWith("##### ") -> { kindVar = MdKind.H5; prefix = 6 }
            indent == 0 && rest.startsWith("#### ") -> { kindVar = MdKind.H4; prefix = 5 }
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
    private class Rule(val re: Regex, val kind: MdKind, val markLen: Int)
    private val codeRe = Regex("`([^`\\n]+)`")
    private val linkRe = Regex("\\[([^\\]\\n]+)]\\(([^)\\s]+)\\)")
    private val sizeRe = Regex("\\{size:(\\d{1,2})\\}(.+?)\\{/size\\}")
    private class ColorRule(val re: Regex, val kind: MdKind)
    private val colorRules = listOf(
        ColorRule(Regex("\\{color:(#[0-9A-Fa-f]{6})\\}(.+?)\\{/color\\}"), MdKind.COLOR_FG),
        ColorRule(Regex("\\{bg:(#[0-9A-Fa-f]{6})\\}(.+?)\\{/bg\\}"), MdKind.COLOR_BG),
    )
    private val rules = listOf(
        Rule(Regex("\\*\\*(?!\\s)(.+?)(?<!\\s)\\*\\*"), MdKind.BOLD, 2),
        Rule(Regex("~~(?!\\s)(.+?)(?<!\\s)~~"), MdKind.STRIKE, 2),
        Rule(Regex("==(?!\\s)(.+?)(?<!\\s)=="), MdKind.HIGHLIGHT, 2),
        Rule(Regex("(?<![*\\w])\\*(?![*\\s])(.+?)(?<![*\\s])\\*(?![*\\w])"), MdKind.ITALIC, 1),
        Rule(Regex("(?<![_\\w])_(?![_\\s])(.+?)(?<![_\\s])_(?![_\\w])"), MdKind.ITALIC, 1),
    )
    fun style(line: String, from: Int, base: Int, out: MutableList<MdSpan>) {
        if (from >= line.length) return
        val masked = BooleanArray(line.length)
        for (m in codeRe.findAll(line, from)) {
            val s = m.range.first
            val e = m.range.last + 1
            for (i in s until e) masked[i] = true
            out += MdSpan(base + s, base + e, MdKind.CODE)
            out += MdSpan(base + s, base + s + 1, MdKind.MARKER)
            out += MdSpan(base + e - 1, base + e, MdKind.MARKER)
        }
        for (m in linkRe.findAll(line, from)) {
            val s = m.range.first
            val e = m.range.last + 1
            if (masked[s] || masked[e - 1]) continue
            val textEnd = s + 1 + m.groupValues[1].length
            out += MdSpan(base + s, base + e, MdKind.LINK)
            out += MdSpan(base + s, base + s + 1, MdKind.MARKER)
            out += MdSpan(base + textEnd, base + e, MdKind.MARKER)
        }
        for (m in sizeRe.findAll(line, from)) {
            val s = m.range.first
            val e = m.range.last + 1
            if (masked[s] || masked[e - 1]) continue
            val size = m.groupValues[1].toIntOrNull()?.coerceIn(10, 48) ?: continue
            val contentStart = m.groups[2]!!.range.first
            out += MdSpan(base + s, base + e, MdKind.SIZE, sizeSp = size.toFloat())
            out += MdSpan(base + s, base + contentStart, MdKind.MARKER)
            out += MdSpan(base + e - 7, base + e, MdKind.MARKER)
            for (i in s until contentStart) masked[i] = true
            for (i in e - 7 until e) masked[i] = true
        }
        for (colorRule in colorRules) {
            for (m in colorRule.re.findAll(line, from)) {
                val s = m.range.first
                val e = m.range.last + 1
                if (masked[s] || masked[e - 1]) continue
                val rgb = m.groupValues[1].substring(1).toLongOrNull(16) ?: continue
                val argb = 0xFF000000L or rgb
                val contentStart = m.groups[2]!!.range.first
                val contentEnd = m.groups[2]!!.range.last + 1
                out += MdSpan(base + s, base + e, colorRule.kind, colorArgb = argb)
                out += MdSpan(base + s, base + contentStart, MdKind.MARKER)
                out += MdSpan(base + contentEnd, base + e, MdKind.MARKER)
                for (i in s until contentStart) masked[i] = true
                for (i in contentEnd until e) masked[i] = true
            }
        }
        for (rule in rules) {
            for (m in rule.re.findAll(line, from)) {
                val s = m.range.first
                val e = m.range.last + 1
                if (masked[s] || masked[e - 1]) continue
                out += MdSpan(base + s, base + e, rule.kind)
                out += MdSpan(base + s, base + s + rule.markLen, MdKind.MARKER)
                out += MdSpan(base + e - rule.markLen, base + e, MdKind.MARKER)
            }
        }
    }
}
