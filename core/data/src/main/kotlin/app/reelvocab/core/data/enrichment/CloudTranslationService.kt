package app.reelvocab.core.data.enrichment

import app.reelvocab.core.common.DEFAULT_SERVER_URL
import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.domain.model.TranslationResult
import app.reelvocab.core.domain.model.TranslationService
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudTranslationService @Inject constructor(
    private val cloud: CloudEnrichmentClient,
) : TranslationService {

    override suspend fun translate(text: String, from: String, to: String): TranslationResult? {
        val term = text.trim()
        if (term.isEmpty()) return null
        val target = TargetLang.Listed(
            when (to.lowercase()) {
                "english", "en" -> "English"
                "chinese", "zh" -> "Chinese"
                "french", "fr" -> "French"
                "german", "de" -> "German"
                "italian", "it" -> "Italian"
                "japanese", "ja" -> "Japanese"
                "korean", "ko" -> "Korean"
                "portuguese", "pt" -> "Portuguese"
                "russian", "ru" -> "Russian"
                "spanish", "es" -> "Spanish"
                "turkish", "tr" -> "Turkish"
                else -> to
            }
        )
        val result = cloud.translate(term, target).getOrNull() ?: return null
        return TranslationResult(
            translation = result.translation,
            sourceLanguage = result.sourceLanguage,
        )
    }

    /**
     * Translates text and throws Exceptions with detailed error messages
     * instead of returning null. Use this when you need error details.
     */
    suspend fun translateWithErrors(text: String, from: String, to: String): TranslationResult {
        val term = text.trim()
        if (term.isEmpty()) throw IllegalArgumentException("Empty text to translate")
        val target = TargetLang.Listed(
            when (to.lowercase()) {
                "english", "en" -> "English"
                "chinese", "zh" -> "Chinese"
                "french", "fr" -> "French"
                "german", "de" -> "German"
                "italian", "it" -> "Italian"
                "japanese", "ja" -> "Japanese"
                "korean", "ko" -> "Korean"
                "portuguese", "pt" -> "Portuguese"
                "russian", "ru" -> "Russian"
                "spanish", "es" -> "Spanish"
                "turkish", "tr" -> "Turkish"
                else -> to
            }
        )
        val result = cloud.translate(term, target)
        return result.getOrElse { throw it }.let { dataTranslation ->
            TranslationResult(
                translation = dataTranslation.translation,
                sourceLanguage = dataTranslation.sourceLanguage,
            )
        }
    }
}
