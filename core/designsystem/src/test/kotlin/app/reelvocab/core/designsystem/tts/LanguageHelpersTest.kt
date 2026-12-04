package app.reelvocab.core.designsystem.tts

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.util.Locale

class LanguageHelpersTest {

    @Test
    fun TurkishName_returnsTurkishLocale() {
        assertThat(localeFromLanguageTag("Turkish")).isEqualTo(Locale("tr"))
    }

    @Test
    fun TurkishIsoCode_returnsTurkishLocale() {
        assertThat(localeFromLanguageTag("tr")).isEqualTo(Locale("tr"))
    }

    @Test
    fun TurkishIsoCodeWithCountry_returnsTurkishLocaleTR() {
        assertThat(localeFromLanguageTag("tr-TR")).isEqualTo(Locale("tr", "TR"))
    }

    @Test
    fun RussianName_returnsRussianLocale() {
        assertThat(localeFromLanguageTag("Russian")).isEqualTo(Locale("ru"))
    }

    @Test
    fun unknownName_returnsNull() {
        assertThat(localeFromLanguageTag("unknown")).isNull()
    }

    @Test
    fun emptyString_returnsNull() {
        assertThat(localeFromLanguageTag("")).isNull()
    }

    @Test
    fun nullTag_returnsNull() {
        assertThat(localeFromLanguageTag(null)).isNull()
    }

    @Test
    fun LANG_AVAILABLE_returnsSpeak() {
        @Suppress("DEPRECATED_STATUS_EXCEPTION")
        val result = 1 // TextToSpeech.LANG_AVAILABLE
        assertThat(decideAvailability(result)).isEqualTo(Availability.SPEAK)
    }

    @Test
    fun LANG_MISSING_DATA_returnsNeedsDownload() {
        @Suppress("DEPRECATED_STATUS_EXCEPTION")
        val result = 2 // TextToSpeech.LANG_MISSING_DATA
        assertThat(decideAvailability(result)).isEqualTo(Availability.NEEDS_DOWNLOAD)
    }

    @Test
    fun LANG_NOT_SUPPORTED_returnsUnsupported() {
        @Suppress("DEPRECATED_STATUS_EXCEPTION")
        val result = 0 // TextToSpeech.LANG_NOT_SUPPORTED
        assertThat(decideAvailability(result)).isEqualTo(Availability.UNSUPPORTED)
    }
}