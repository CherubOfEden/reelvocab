package app.reelvocab.core.designsystem.tts

import java.util.Locale

enum class Availability {
    SPEAK, NEEDS_DOWNLOAD, UNSUPPORTED
}

fun localeFromLanguageTag(tag: String?): Locale? {
    if (tag.isNullOrBlank()) return null
    
    // Try as ISO code (e.g., "tr", "tr-TR")
    val locale = Locale.forLanguageTag(tag.replace("_", "-"))
    if (locale.language.isNotEmpty()) return locale
    
    // Try as English name (e.g., "Turkish")
    val english = Locale.ENGLISH
    return Locale.getAvailableLocales().find { 
        it.getDisplayLanguage(english).equals(tag, ignoreCase = true) 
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
