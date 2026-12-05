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
        // TextToSpeech.LANG_AVAILABLE = 0
        assertEquals(Availability.SPEAK, decideAvailability(0))
    }

    @Test
    fun LANG_MISSING_DATA_returnsNeedsDownload() {
        // TextToSpeech.LANG_MISSING_DATA = -1
        assertEquals(Availability.NEEDS_DOWNLOAD, decideAvailability(-1))
    }

    @Test
    fun LANG_NOT_SUPPORTED_returnsUnsupported() {
        // TextToSpeech.LANG_NOT_SUPPORTED = -2
        assertEquals(Availability.UNSUPPORTED, decideAvailability(-2))
    }
}