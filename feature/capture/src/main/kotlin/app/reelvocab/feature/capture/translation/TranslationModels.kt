package app.reelvocab.feature.capture.translation

import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.data.translation.TranslationResult
import app.reelvocab.core.data.translation.TranslationClient
import app.reelvocab.core.data.translation.NotUnderstoodException
import app.reelvocab.core.data.translation.buildTranslateJson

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
