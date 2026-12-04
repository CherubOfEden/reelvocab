package app.reelvocab.core.designsystem.tts

import java.util.Locale

class LanguageHelpersTest {
    fun runTests() {
        assert(localeFromLanguageTag("Turkish") == Locale("tr"))
        assert(localeFromLanguageTag("tr") == Locale("tr"))
        assert(localeFromLanguageTag("tr-TR") == Locale("tr", "TR"))
        assert(localeFromLanguageTag("Russian") == Locale("ru"))
        assert(localeFromLanguageTag("unknown") == null)
        assert(localeFromLanguageTag("") == null)
        assert(decideAvailability(android.speech.tts.TextToSpeech.LANG_AVAILABLE) == Availability.SPEAK)
        assert(decideAvailability(android.speech.tts.TextToSpeech.LANG_MISSING_DATA) == Availability.NEEDS_DOWNLOAD)
        assert(decideAvailability(android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) == Availability.UNSUPPORTED)
        println("All tests passed")
    }
}
