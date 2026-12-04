package app.reelvocab.core.designsystem.tts

import java.util.Locale

enum class Availability {
    SPEAK, NEEDS_DOWNLOAD, UNSUPPORTED
}

private val isoLanguages: Set<String> by lazy { Locale.getISOLanguages().toSet() }

fun localeFromLanguageTag(tag: String?): Locale? {
    if (tag.isNullOrBlank()) return null
    val trimmed = tag.trim()
    if (trimmed.equals("unknown", ignoreCase = true) || trimmed.equals("und", ignoreCase = true)) {
        return null
    }
    
    // Try as ISO code (e.g., "tr", "tr-TR")
    val normalized = trimmed.replace("_", "-")
    if (normalized.length == 2 || normalized.contains("-")) {
        val locale = Locale.forLanguageTag(normalized)
        if (locale.language.isNotEmpty() && isoLanguages.contains(locale.language)) {
            return locale
        }
    }
    
    // Try as English name (e.g., "Turkish")
    val english = Locale.ENGLISH
    val byDisplay = Locale.getAvailableLocales().find {
        it.getDisplayLanguage(english).equals(trimmed, ignoreCase = true)
    }
    if (byDisplay != null) {
        return Locale(byDisplay.language)
    }

    // Common fallback names in case JVM locale data is minimal
    return when (trimmed.lowercase()) {
        "english" -> Locale.ENGLISH
        "turkish" -> Locale("tr")
        "russian" -> Locale("ru")
        "french" -> Locale.FRENCH
        "german" -> Locale.GERMAN
        "spanish" -> Locale("es")
        "italian" -> Locale.ITALIAN
        "japanese" -> Locale.JAPANESE
        "korean" -> Locale.KOREAN
        "chinese" -> Locale.CHINESE
        "portuguese" -> Locale("pt")
        "arabic" -> Locale("ar")
        "hindi" -> Locale("hi")
        "dutch" -> Locale("nl")
        "polish" -> Locale("pl")
        "swedish" -> Locale("sv")
        else -> null
    }
}

fun decideAvailability(result: Int): Availability {
    return when (result) {
        android.speech.tts.TextToSpeech.LANG_AVAILABLE,
        android.speech.tts.TextToSpeech.LANG_COUNTRY_AVAILABLE,
        android.speech.tts.TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE -> Availability.SPEAK
        android.speech.tts.TextToSpeech.LANG_MISSING_DATA -> Availability.NEEDS_DOWNLOAD
        else -> Availability.UNSUPPORTED
    }
}
