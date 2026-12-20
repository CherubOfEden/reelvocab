package app.reelvocab.feature.today.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DifficultyLevelTest {

    @Test
    fun difficultyToLevel_1_isA2() {
        assertEquals("A2", difficultyToLevel(1))
    }

    @Test
    fun difficultyToLevel_2_isB1() {
        assertEquals("B1", difficultyToLevel(2))
    }

    @Test
    fun difficultyToLevel_3_isB2() {
        assertEquals("B2", difficultyToLevel(3))
    }

    @Test
    fun difficultyToLevel_4_isC1() {
        assertEquals("C1", difficultyToLevel(4))
    }

    @Test
    fun difficultyToLevel_5_isC2() {
        assertEquals("C2", difficultyToLevel(5))
    }

    @Test
    fun difficultyToLevel_null_isNull() {
        assertNull(difficultyToLevel(null))
    }

    @Test
    fun difficultyToLevel_99_isNull() {
        assertNull(difficultyToLevel(99))
    }
}
