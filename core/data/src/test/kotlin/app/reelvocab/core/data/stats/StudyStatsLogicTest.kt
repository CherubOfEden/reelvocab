package app.reelvocab.core.data.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class StudyStatsLogicTest {

    private val london = ZoneId.of("Europe/London")
    private val newYork = ZoneId.of("America/New_York")

    @Test
    fun `studyDayOf correctly maps instants`() {
        assertEquals(
            LocalDate.of(2026, 12, 1),
            studyDayOf(Instant.parse("2026-12-02T01:30:00Z").atZone(london).toInstant(), london),
        )
        assertEquals(
            LocalDate.of(2026, 12, 2),
            studyDayOf(Instant.parse("2026-12-02T04:00:00Z").atZone(london).toInstant(), london),
        )
        assertEquals(
            LocalDate.of(2026, 12, 1),
            studyDayOf(Instant.parse("2026-12-02T03:59:59Z").atZone(london).toInstant(), london),
        )
    }

    @Test
    fun `studyDayOf handles DST spring-forward and fall-back`() {
        // London spring-forward 2027-03-28
        val springInstant = Instant.parse("2027-03-28T10:00:00Z")
        assertEquals(
            LocalDate.of(2027, 3, 28),
            studyDayOf(springInstant, london),
        )

        // New York fall-back 2026-11-01
        val fallInstant = Instant.parse("2026-11-01T10:00:00Z")
        assertEquals(
            LocalDate.of(2026, 11, 1),
            studyDayOf(fallInstant, newYork),
        )

        // Ambiguous hour 01:30 during fallback (-04:00 vs -05:00)
        // With dayStart=4, hour 01:30 belongs to the previous calendar day.
        val dt1 = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, java.time.ZoneOffset.ofHours(-4)).toInstant()
        val dt2 = ZonedDateTime.of(2026, 11, 1, 1, 30, 0, 0, java.time.ZoneOffset.ofHours(-5)).toInstant()
        assertEquals(LocalDate.of(2026, 10, 31), studyDayOf(dt1, newYork))
        assertEquals(LocalDate.of(2026, 10, 31), studyDayOf(dt2, newYork))

        // If dayStart=0, hour 01:30 belongs to 2026-11-01 for both instants:
        assertEquals(LocalDate.of(2026, 11, 1), studyDayOf(dt1, newYork, 0))
        assertEquals(LocalDate.of(2026, 11, 1), studyDayOf(dt2, newYork, 0))
    }

    @Test
    fun `dueCount correctly counts`() {
        val cards = listOf(
            StudyCardInput("1", 0, 1000, null),
            StudyCardInput("2", 0, 3000, null),
            StudyCardInput("3", 0, 5000, null),
        )
        assertEquals(1, dueCount(cards, 2000))
        assertEquals(2, dueCount(cards, 3000))
        assertEquals(0, dueCount(emptyList(), 2000))
    }

    @Test
    fun `newToday correctly counts`() {
        val cards = listOf(
            StudyCardInput("1", Instant.parse("2026-12-01T03:00:00Z").toEpochMilli(), 0, null),
            StudyCardInput("2", Instant.parse("2026-12-01T05:00:00Z").toEpochMilli(), 0, null),
        )
        val day = LocalDate.of(2026, 12, 1)
        // Card 2 (05:00Z) is 05:00 London >= 04:00 -> studyDay 2026-12-01
        assertEquals(1, newToday(cards, day, london))

        // Card 1 (03:00Z) is 03:00 London < 04:00 -> studyDay 2026-11-30
        val prevDay = LocalDate.of(2026, 11, 30)
        assertEquals(1, newToday(cards, prevDay, london))
    }

    @Test
    fun `streakOf correctly calculates streaks`() {
        val dec1 = LocalDate.of(2026, 12, 1)
        val dec2 = LocalDate.of(2026, 12, 2)
        val dec3 = LocalDate.of(2026, 12, 3)
        val dec4 = LocalDate.of(2026, 12, 4)
        val dec5 = LocalDate.of(2026, 12, 5)

        val reviewDays = setOf(dec1, dec2, dec3)

        assertEquals(StreakInfo(3, 3, true, false), streakOf(reviewDays, dec3))
        assertEquals(StreakInfo(3, 3, false, true), streakOf(reviewDays, dec4))
        assertEquals(StreakInfo(0, 3, false, false), streakOf(reviewDays, dec5))

        val reviewDays2 = setOf(dec1, dec3, dec4, dec5)
        assertEquals(StreakInfo(3, 3, true, false), streakOf(reviewDays2, dec5))
        assertEquals(StreakInfo(0, 0, false, false), streakOf(emptySet(), dec1))
    }

    @Test
    fun `goalProgress clamps correctly`() {
        assertEquals(0.6f, goalProgress(6, 10))
        assertEquals(1.0f, goalProgress(10, 10))
        assertEquals(1.0f, goalProgress(15, 10))
        assertEquals(0.0f, goalProgress(0, 10))
        assertEquals(0.0f, goalProgress(5, 0))
    }

    @Test
    fun `pickHighValue filters and scores correctly`() {
        val candidates = listOf(
            DictionaryCandidate("apple", "noun", "ap-el", 5000, 2, true, false), // 2 + 1 + 1 = 4
            DictionaryCandidate("banana", "noun", null, 1000, 2, true, false), // 2 + 0 + 0 = 2
            DictionaryCandidate("deckword", "noun", "dw", 5000, 2, true, false), // deck excluded
            DictionaryCandidate("recentword", "noun", "rw", 5000, 2, true, false), // recent excluded
            DictionaryCandidate("blockword", "noun", "bw", 5000, 2, true, false), // blocklist excluded
            DictionaryCandidate("offensive", "noun", "of", 5000, 2, true, true, true), // offensive excluded
            DictionaryCandidate("proper noun", "proper noun", "pn", 5000, 2, true, false), // proper noun excluded
            DictionaryCandidate("a long phrase", "noun", "ph", 5000, 2, true, true), // phrase
        )

        val studyDay = LocalDate.of(2026, 1, 1) // epochDay 20454 + seed 1 = 20455 % 4 != 0 -> phrase excluded
        val pick = pickHighValue(
            candidates = candidates,
            deckWordIds = setOf("deckword"),
            recentIds = setOf("recentword"),
            blocklist = setOf("blockword"),
            studyDay = studyDay,
            seed = 1L,
        )

        assertNotNull(pick)
        assertEquals("apple", pick?.word)
    }

    @Test
    fun `pickHighValue phrase gating allows phrases 1 in 4 days`() {
        val candidates = listOf(
            DictionaryCandidate("to be or not to be", "phrase", null, null, 1, false, true),
        )
        var phraseWins = 0
        val baseDay = LocalDate.of(2026, 1, 1)
        for (i in 0 until 100) {
            val day = baseDay.plusDays(i.toLong())
            val pick = pickHighValue(candidates, emptySet(), emptySet(), emptySet(), day, 0L)
            if (pick != null) phraseWins++
        }
        // 100 days / 4 = 25 wins
        assertEquals(25, phraseWins)
    }

    @Test
    fun `pickHighValue deterministic and handles ties`() {
        val candidates = listOf(
            DictionaryCandidate("alpha", "noun", null, null, 1, false, false),
            DictionaryCandidate("beta", "noun", null, null, 1, false, false),
        )
        val day = LocalDate.of(2026, 1, 1)
        val p1 = pickHighValue(candidates, emptySet(), emptySet(), emptySet(), day, 42L)
        val p2 = pickHighValue(candidates, emptySet(), emptySet(), emptySet(), day, 42L)
        assertEquals(p1?.word, p2?.word)

        val diffDay = LocalDate.of(2026, 1, 2)
        val p3 = pickHighValue(candidates, emptySet(), emptySet(), emptySet(), diffDay, 42L)
        assertNotNull(p3)
    }
}
