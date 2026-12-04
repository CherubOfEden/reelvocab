package app.reelvocab.core.designsystem.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class LanguageHelpersTest {

    @Test
    fun TurkishName_returnsTurkishLocale() {
        assertEquals(Locale("tr"), localeFromLanguageTag("Turkish"))
    }

    @Test
    fun TurkishIsoCode_returnsTurkishLocale() {
        assertEquals(Locale("tr"), localeFromLanguageTag("tr"))
    }

    @Test
    fun TurkishIsoCodeWithCountry_returnsTurkishLocaleTR() {
        assertEquals(Locale("tr", "TR"), localeFromLanguageTag("tr-TR"))
    }

    @Test
    fun RussianName_returnsRussianLocale() {
        assertEquals(Locale("ru"), localeFromLanguageTag("Russian"))
    }

    @Test
    fun unknownName_returnsNull() {
        assertNull(localeFromLanguageTag("unknown"))
    }

    @Test
    fun emptyString_returnsNull() {
        assertNull(localeFromLanguageTag(""))
    }

    @Test
    fun nullTag_returnsNull() {
        assertNull(localeFromLanguageTag(null))
    }

    @Test
    fun LANG_AVAILABLE_returnsSpeak() {
        val result = 1 // TextToSpeech.LANG_AVAILABLE
        assertEquals(Availability.SPEAK, decideAvailability(result))
    }

    @Test
    fun LANG_MISSING_DATA_returnsNeedsDownload() {
        val result = 2 // TextToSpeech.LANG_MISSING_DATA
        assertEquals(Availability.NEEDS_DOWNLOAD, decideAvailability(result))
    }

    @Test
    fun LANG_NOT_SUPPORTED_returnsUnsupported() {
        val result = 0 // TextToSpeech.LANG_NOT_SUPPORTED
        assertEquals(Availability.UNSUPPORTED, decideAvailability(result))
    }
}