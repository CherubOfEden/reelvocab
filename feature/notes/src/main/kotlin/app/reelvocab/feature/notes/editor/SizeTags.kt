package app.reelvocab.feature.notes.editor

private val sizeOpenRe = Regex("\\{size:\\d{1,2}\\}")
private val colorOpenRe = Regex("\\{color:#[0-9A-Fa-f]{6}\\}")
private val bgOpenRe = Regex("\\{bg:#[0-9A-Fa-f]{6}\\}")

fun stripSizeTags(text: String): String =
    text.replace(sizeOpenRe, "").replace("{/size}", "")

fun stripFormatTags(text: String): String =
    stripSizeTags(text)
        .replace(colorOpenRe, "")
        .replace("{/color}", "")
        .replace(bgOpenRe, "")
        .replace("{/bg}", "")
