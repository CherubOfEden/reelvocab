package app.reelvocab.core.data.home

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CinemaCycleTest {

    private val day = LocalDate.of(2026, 12, 16)
    private val seed = 42L

    private fun ids(n: Int): List<String> = (1..n).map { "id-$it" }

    @Test
    fun restore_sameDay_savedState_returnsSameCard() {
        val pool = ids(62)
        val nowMs = 1_000_000L
        val first = CinemaCycle.restore(pool, day, null, emptyList(), nowMs, seed)
        val pickedId = first.pickedId
        assertNotNull(pickedId)
        val pickedIdValue = pickedId!!

        val seen = listOf(SeenRecord(pickedIdValue, nowMs))
        val restarted = CinemaCycle.restore(pool, day, first.state, seen, nowMs + 5_000L, seed)
        assertEquals(pickedIdValue, restarted.pickedId)
        assertEquals(first.state, restarted.state)
    }

    @Test
    fun another_threeCycles_areUnique() {
        val pool = ids(62)
        var nowMs = 1_000_000L
        val first = CinemaCycle.restore(pool, day, null, emptyList(), nowMs, seed)
        val firstId = first.pickedId
        assertNotNull(firstId)
        val firstIdValue = firstId!!
        val shown = mutableListOf(firstIdValue)
        val seen = mutableListOf(SeenRecord(firstIdValue, nowMs))
        var state = first.state

        repeat(3) { step ->
            nowMs += 1_000L
            val next = CinemaCycle.another(pool, day, state, seen, nowMs, seed)
            val nextId = next.pickedId
            assertNotNull(nextId)
            val nextIdValue = nextId!!
            assertFalse("repeat at cycle ${step + 1}", nextIdValue in shown)
            shown += nextIdValue
            seen += SeenRecord(nextIdValue, nowMs)
            state = next.state
        }

        assertEquals(4, shown.toSet().size)
        assertEquals(CinemaCycle.CARDS_PER_DAY, shown.toSet().size)
        assertEquals(CinemaCycle.MAX_CYCLES, state.cycleUsed)
        assertFalse(CinemaCycle.canShowAnother(state.cycleUsed))
        val extra = CinemaCycle.another(pool, day, state, seen, nowMs + 1_000L, seed)
        assertEquals(CinemaCycle.MAX_CYCLES, extra.state.cycleUsed)
        assertEquals(shown.last(), extra.pickedId)
    }

    @Test
    fun fourCardsPerDay_thenAnotherUnavailable() {
        assertTrue(CinemaCycle.canShowAnother(0))
        assertTrue(CinemaCycle.canShowAnother(1))
        assertTrue(CinemaCycle.canShowAnother(2))
        assertFalse(CinemaCycle.canShowAnother(3))
        assertEquals(4, CinemaCycle.CARDS_PER_DAY)
    }

    @Test
    fun restore_62Pool_neverRepeatsUntilExhausted_thenReleasesOldestHalf() {
        val pool = ids(62)
        val seen = mutableListOf<SeenRecord>()
        val shown = mutableListOf<String>()
        var nowMs = 1_000_000L

        repeat(62) { index ->
            val result = CinemaCycle.restore(
                poolIds = pool,
                studyDay = day.plusDays(index.toLong()),
                savedState = null,
                seenRecords = seen,
                nowMs = nowMs,
                seed = seed,
            )
            val picked = result.pickedId
            assertNotNull(picked)
            val pickedId = picked!!
            assertFalse("repeat at day $index", pickedId in shown)
            assertTrue(result.releasedIds.isEmpty())
            shown += pickedId
            seen += SeenRecord(pickedId, nowMs)
            nowMs += 1_000L
        }

        assertEquals(62, shown.toSet().size)
        val next = CinemaCycle.restore(
            poolIds = pool,
            studyDay = day.plusDays(62),
            savedState = null,
            seenRecords = seen,
            nowMs = nowMs,
            seed = seed,
        )
        val nextId = next.pickedId
        assertNotNull(nextId)
        assertEquals(31, next.releasedIds.size)
        assertEquals(shown.take(31).toSet(), next.releasedIds)
        assertTrue(nextId!! in next.releasedIds)
    }
}
