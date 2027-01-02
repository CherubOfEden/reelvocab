package app.reelvocab.feature.notes.editor

private val sizeOpenRe = Regex("\\{size:\\d{1,2}\\}")

fun stripSizeTags(text: String): String =
    text.replace(sizeOpenRe, "").replace("{/size}", "")
