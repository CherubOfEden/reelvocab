package app.reelvocab.feature.capture.translation

sealed interface TargetLang {
    data class Listed(val englishName: String) : TargetLang
    data class Custom(val text: String) : TargetLang
}

data class TranslationResult(
    val translation: String,
    val sourceLanguage: String,
    val targetLanguage: String
)

enum class TranslationStatus {
    Idle,
    Loading,
    Ready,
    Error,
    NotUnderstood
}

data class TranslationUiState(
    val status: TranslationStatus = TranslationStatus.Idle,
    val live: Boolean = false,
    val text: String = "",
    val translation: String = "",
    val sourceLanguage: String? = null,
    val targetShown: String? = null,
    val alreadyInTarget: Boolean = false
)

interface TranslationClient {
    suspend fun translate(query: String, target: TargetLang): Result<TranslationResult>
}

class NotUnderstoodException : Exception()

fun buildTranslateJson(query: String, target: TargetLang): String {
    val escapedQuery = escapeJsonString(query)
    val targetField = when (target) {
        is TargetLang.Listed -> "\"targetLang\":\"${escapeJsonString(target.englishName)}\""
        is TargetLang.Custom -> "\"targetLang\":\"${escapeJsonString(target.text)}\",\"targetLangFreeText\":true"
    }
    return "{\"query\":\"$escapedQuery\",\"type\":\"translate\",$targetField}"
}

private fun escapeJsonString(str: String): String {
    val sb = StringBuilder()
    for (c in str) {
        when (c) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\b' -> sb.append("\\b")
            '\u000C' -> sb.append("\\f")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> {
                if (c.code < 32 || c.code > 126) {
                    sb.append(String.format("\\u%04x", c.code))
                } else {
                    sb.append(c)
                }
            }
        }
    }
    return sb.toString()
}
