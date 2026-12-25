package app.reelvocab.feature.today.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePreviewsTest {

    private fun card(id: Long, word: String = "word$id", meaning: String = "meaning $id") =
        PreviewCard(id = id, word = word, meaning = meaning)

    @Test
    fun previewRows_limitsToThreeRows() {
        val result = previewRows((1L..5L).map { card(it) }, limit = 3)

        assertEquals(3, result.rows.size)
        assertEquals(listOf("word1", "word2", "word3"), result.rows.map { it.word })
    }

    @Test
    fun previewRows_truncatesLongMeanings() {
        val longMeaning = "a".repeat(PREVIEW_MEANING_MAX_CHARS + 40)
        val result = previewRows(listOf(card(1, meaning = longMeaning)), limit = 3)

        val row = result.rows.single()
        assertEquals(PREVIEW_MEANING_MAX_CHARS, row.meaning.length)
        assertTrue(row.meaning.endsWith("\u2026"))
        assertEquals(longMeaning, row.fullMeaning)
    }

    @Test
    fun previewRows_countsMoreCards() {
        val result = previewRows((1L..5L).map { card(it) }, limit = 3)

        assertEquals(2, result.moreCount)
    }

    @Test
    fun previewRows_usesStableAccentCycle() {
        val four = previewRows((1L..4L).map { card(it) }, limit = 4)
        assertEquals(
            listOf(PreviewAccent.Gold, PreviewAccent.Teal, PreviewAccent.Rose, PreviewAccent.Violet),
            four.rows.map { it.accent },
        )

        val five = previewRows((1L..5L).map { card(it) }, limit = 5)
        assertEquals(PreviewAccent.Gold, five.rows[4].accent)
    }

    @Test
    fun previewRows_usesTotalCountForMoreWhenRowsArePreloaded() {
        val result = previewRows(
            cards = (1L..3L).map { card(it) },
            limit = 3,
            totalCount = 10,
        )

        assertEquals(3, result.rows.size)
        assertEquals(7, result.moreCount)
    }
}
