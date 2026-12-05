package app.reelvocab.feature.capture.translation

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
    val alreadyInTarget: Boolean = false,
    val error: String? = null
)
