package app.reelvocab.core.data.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThemeLabStoreTest {

    @Test
    fun colorsRoundTripThroughStorage() {
        val colors = listOf(0xFF4A1F35L, 0xFF9E6B7CL)
        assertEquals(colors, decodeColors(encodeColors(colors)))
    }

    @Test
    fun invalidStoredColorsAreIgnored() {
        assertNull(decodeColors(""))
        assertNull(decodeColors("zzzzzz"))
        assertNull(decodeColors("100000000"))
    }

    @Test
    fun stateFallsBackToOriginalColors() {
        val original = listOf(0xFF4A1F35L, 0xFF9E6B7CL)
        val state = ThemeLabState(
            activeComboId = "2a",
            editedColors = mapOf("2b" to listOf(0xFF000000L)),
        )
        assertEquals(original, state.colorsFor("2a", original))
        assertEquals(listOf(0xFF000000L), state.colorsFor("2b", original))
    }
}
