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
    fun pickDaily_smallList_excludesRecentIds() {
        val list = ids(20)
        val recent = ids(15).toSet()
        val picked = DailyPick.pickDaily(list, day, seed, recent)
        assertNotNull(picked)
        assertFalse(picked in recent)
    }

    @Test
    fun pickDaily_allRecent_releasesOldestHalf() {
        val list = ids(10)
        val seen = list.mapIndexed { index, id -> SeenRecord(id, index.toLong()) }
        val result = DailyPick.pickDaily(list, day, seed, seen, nowMs = 1_000L)
        assertEquals((1..5).map { "id-$it" }.toSet(), result.releasedIds)
        val pickedId = result.pickedId
        assertNotNull(pickedId)
        assertTrue(pickedId!! in result.releasedIds)
    }

    @Test
    fun pickDaily_seenOlderThan90Days_isEligibleAgain() {
        val list = ids(4)
        val nowMs = 10_000_000_000L
        val old = nowMs - DailyPick.SEEN_RETENTION_MS - 1L
        val seen = list.map { SeenRecord(it, old) }
        val result = DailyPick.pickDaily(list, day, seed, seen, nowMs)
        val pickedId = result.pickedId
        assertNotNull(pickedId)
        assertTrue(pickedId!! in list)
        assertTrue(result.releasedIds.isEmpty())
    }

    @Test
    fun pickDaily_62Pool_neverRepeatsUntilExhausted_thenReleasesOldestHalf() {
        val pool = ids(62)
        val seen = mutableListOf<SeenRecord>()
        val shown = mutableListOf<String>()
        var nowMs = 1_000_000L

        repeat(62) { index ->
            val result = DailyPick.pickDaily(pool, day.plusDays(index.toLong()), seed, seen, nowMs)
            val picked = result.pickedId
            assertNotNull(picked)
            val pickedId = picked!!
            assertFalse("repeat at index $index", pickedId in shown)
            assertTrue(result.releasedIds.isEmpty())
            shown += pickedId
            seen.removeAll { it.id in result.releasedIds }
            seen += SeenRecord(pickedId, nowMs)
            nowMs += 1_000L
        }

        assertEquals(62, shown.toSet().size)
        val next = DailyPick.pickDaily(pool, day.plusDays(62), seed, seen, nowMs)
        val nextId = next.pickedId
        assertNotNull(nextId)
        assertEquals(31, next.releasedIds.size)
        assertEquals(shown.take(31).toSet(), next.releasedIds)
        assertTrue(nextId!! in next.releasedIds)
    }

    @Test
    fun pickDaily_recordsOverload_isDeterministicForSeedAndDay() {
        val pool = ids(62)
        val seen = pool.take(10).mapIndexed { index, id -> SeenRecord(id, index.toLong()) }
        val first = DailyPick.pickDaily(pool, day, seed, seen, 10_000L)
        val second = DailyPick.pickDaily(pool, day, seed, seen, 10_000L)
        assertEquals(first, second)
    }

    @Test
    fun isFactDay_evenIsTrue_oddIsFalse() {
        val even = LocalDate.ofEpochDay(100L)
        val odd = LocalDate.ofEpochDay(101L)
        assertTrue(DailyPick.isFactDay(even))
        assertFalse(DailyPick.isFactDay(odd))
    }
}
