package app.reelvocab.core.data.home

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyPickTest {

    private val day = LocalDate.of(2026, 12, 16)
    private val seed = 42L

    private fun ids(n: Int): List<String> = (1..n).map { "id-$it" }

    @Test
    fun pickDaily_emptyList_returnsNull() {
        assertNull(DailyPick.pickDaily(emptyList(), day, seed, emptySet()))
    }

    @Test
    fun pickDaily_singleItem_returnsThatItem() {
        assertEquals("only", DailyPick.pickDaily(listOf("only"), day, seed, emptySet()))
    }

    @Test
    fun pickDaily_fiveItems_isDeterministic() {
        val list = ids(5)
        val a = DailyPick.pickDaily(list, day, seed, emptySet())
        val b = DailyPick.pickDaily(list, day, seed, emptySet())
        assertNotNull(a)
        assertTrue(a in list)
        assertEquals(a, b)
    }

    @Test
    fun pickDaily_fiveItems_differentDay_isInList() {
        val list = ids(5)
        val a = DailyPick.pickDaily(list, day, seed, emptySet())
        val b = DailyPick.pickDaily(list, day.plusDays(1), seed, emptySet())
        assertTrue(a in list)
        assertTrue(b in list)
    }

    @Test
    fun pickDaily_largeList_excludesRecentIds() {
        val list = ids(50)
        val recent = ids(10).toSet()
        val picked = DailyPick.pickDaily(list, day, seed, recent)
        assertNotNull(picked)
        assertFalse(picked in recent)
    }

    @Test
    fun pickDaily_allRecent_returnsNull() {
        val list = ids(50)
        assertNull(DailyPick.pickDaily(list, day, seed, list.toSet()))
    }

    @Test
    fun pickDaily_smallList_ignoresRecentIds() {
        val list = ids(20)
        val recent = ids(15).toSet()
        val picked = DailyPick.pickDaily(list, day, seed, recent)
        assertNotNull(picked)
        assertTrue(picked in list)
    }

    @Test
    fun isFactDay_evenIsTrue_oddIsFalse() {
        val even = LocalDate.ofEpochDay(100L)
        val odd = LocalDate.ofEpochDay(101L)
        assertTrue(DailyPick.isFactDay(even))
        assertFalse(DailyPick.isFactDay(odd))
    }
}
