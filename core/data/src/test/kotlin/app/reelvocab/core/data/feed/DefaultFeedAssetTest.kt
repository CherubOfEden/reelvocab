package app.reelvocab.core.data.feed

import java.io.File
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultFeedAssetTest {

    private val now = Instant.parse("2026-12-16T00:00:00Z").toEpochMilli()

    private fun readAsset(): String {
        val classLoader = javaClass.classLoader
        for (name in listOf("feed_default.json", "assets/feed_default.json")) {
            classLoader?.getResourceAsStream(name)?.use { stream ->
                return stream.readBytes().toString(Charsets.UTF_8)
            }
        }
        val candidates = listOf(
            "src/main/assets/feed_default.json",
            "core/data/src/main/assets/feed_default.json",
            "../core/data/src/main/assets/feed_default.json",
        )
        for (path in candidates) {
            val file = File(path)
            if (file.exists()) return file.readText()
        }
        throw AssertionError("feed_default.json not found on classpath or at $candidates")
    }

    @Test
    fun bundledAsset_isValid() {
        val raw = readAsset()
        val result = FeedParser.parse(raw, now)
        assertTrue("expected Ok but was $result", result is FeedParseResult.Ok)
        val feed = (result as FeedParseResult.Ok).feed

        assertEquals(1, feed.version)
        assertTrue("facts >= 50 but was ${feed.facts.size}", feed.facts.size >= 50)
        assertTrue("recommendations >= 25 but was ${feed.recommendations.size}", feed.recommendations.size >= 25)

        val allowedCategories = setOf("history", "technique", "awards", "technology")
        feed.facts.forEach { fact ->
            assertTrue("fact text length ${fact.text.length} for ${fact.id}", fact.text.length in 60..220)
            assertTrue("invalid category ${fact.category} for ${fact.id}", fact.category != null && fact.category in allowedCategories)
            assertFalse("fact reviewed should be false: ${fact.id}", fact.reviewed)
        }

        val allowedListening = setOf("easy", "medium", "hard")
        feed.recommendations.forEach { rec ->
            assertTrue("blank title for ${rec.id}", rec.title.isNotBlank())
            assertTrue("year out of range ${rec.year} for ${rec.id}", rec.year in 1900..2026)
            assertTrue("invalid listening ${rec.listening} for ${rec.id}", rec.listening in allowedListening)
            assertFalse("rec reviewed should be false: ${rec.id}", rec.reviewed)
        }

        val ids = feed.facts.map { it.id } + feed.recommendations.map { it.id }
        assertEquals("duplicate ids found", ids.size, ids.toSet().size)
    }
}
