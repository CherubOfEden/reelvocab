package app.reelvocab.core.data.feed

import app.reelvocab.core.data.db.FeedItemDao
import app.reelvocab.core.data.db.FeedItemEntity
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedRepositoryTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private class FakeFeedItemDao : FeedItemDao() {
        val rows = mutableListOf<FeedItemEntity>()
        private var nextId = 1L

        override suspend fun readAll(): List<FeedItemEntity> = rows.sortedBy { it.id }

        override suspend fun readByType(type: String): List<FeedItemEntity> =
            rows.filter { it.itemType == type }

        override suspend fun readLastFetchedAtMs(): Long? = rows.maxOfOrNull { it.fetchedAtMs }

        override suspend fun clear() {
            rows.clear()
        }

        override suspend fun insertAll(items: List<FeedItemEntity>) {
            items.forEach { rows.add(it.copy(id = nextId++)) }
        }
    }

    @Test
    fun roundTripFact() {
        val fact = FeedFact(id = "f1", text = "Some fact", category = "history", reviewed = true)
        val encoded = json.encodeToString(FeedFact.serializer(), fact)
        val decoded = json.decodeFromString(FeedFact.serializer(), encoded)
        assertEquals(fact, decoded)
    }

    @Test
    fun roundTripRecommendation() {
        val rec = FeedRecommendation(
            id = "r1",
            title = "Some Film",
            year = 2020,
            hook = "A hook",
            listening = "hard",
            genre = "drama",
            reviewed = true,
        )
        val encoded = json.encodeToString(FeedRecommendation.serializer(), rec)
        val decoded = json.decodeFromString(FeedRecommendation.serializer(), encoded)
        assertEquals(rec, decoded)
    }

    @Test
    fun roundTripAnnouncement() {
        val announcement = FeedAnnouncement(id = "a1", text = "Hello", validTo = "2027-01-01T00:00:00Z")
        val encoded = json.encodeToString(FeedAnnouncement.serializer(), announcement)
        val decoded = json.decodeFromString(FeedAnnouncement.serializer(), encoded)
        assertEquals(announcement, decoded)
    }

    @Test
    fun roundTripEmptyFeedJson() {
        val feed = FeedJson()
        val encoded = json.encodeToString(FeedJson.serializer(), feed)
        val decoded = json.decodeFromString(FeedJson.serializer(), encoded)
        assertEquals(feed, decoded)
    }

    @Test
    fun roundTripFeedJsonWithItems() {
        val feed = FeedJson(
            announcement = FeedAnnouncement("a1", "Notice", "2027-01-01T00:00:00Z"),
            facts = listOf(FeedFact("f1", "Fact one"), FeedFact("f2", "Fact two", "science")),
            recommendations = listOf(FeedRecommendation("r1", "Title", 2020, "hook")),
        )
        val encoded = json.encodeToString(FeedJson.serializer(), feed)
        val decoded = json.decodeFromString(FeedJson.serializer(), encoded)
        assertEquals(feed, decoded)
    }

    @Test
    fun replaceCache_thenReadCachedFeed_roundTrips() = runBlocking {
        val repo = FeedRepository(FakeFeedItemDao())
        val feed = FeedJson(
            announcement = FeedAnnouncement("a1", "Notice", "2027-01-01T00:00:00Z"),
            facts = listOf(FeedFact("f1", "Fact one"), FeedFact("f2", "Fact two")),
            recommendations = listOf(FeedRecommendation("r1", "Title", 2020, "hook")),
        )
        repo.replaceCache(feed, 1000L)

        val cached = repo.readCachedFeed()
        assertNotNull(cached)
        assertEquals(feed.facts, cached!!.facts)
        assertEquals(feed.recommendations, cached.recommendations)
        assertEquals(feed.announcement, cached.announcement)
        assertEquals(1000L, repo.readLastFetchedAtMs() ?: -1L)
    }

    @Test
    fun replaceCache_replacesExistingRows() = runBlocking {
        val dao = FakeFeedItemDao()
        val repo = FeedRepository(dao)
        repo.replaceCache(FeedJson(facts = listOf(FeedFact("f1", "one"))), 1L)
        repo.replaceCache(FeedJson(facts = listOf(FeedFact("f2", "two"))), 2L)
        assertEquals(1, dao.rows.size)
        assertEquals("f2", dao.rows[0].itemId)
    }

    @Test
    fun clear_emptiesTable() = runBlocking {
        val repo = FeedRepository(FakeFeedItemDao())
        repo.replaceCache(FeedJson(facts = listOf(FeedFact("f1", "one"))), 1L)
        repo.clear()
        assertNull(repo.readCachedFeed())
    }

    @Test
    fun readLastFetchedAtMs_nullOnEmpty_maxOnNonEmpty() = runBlocking {
        val repo = FeedRepository(FakeFeedItemDao())
        assertNull(repo.readLastFetchedAtMs())
        repo.replaceCache(FeedJson(facts = listOf(FeedFact("f1", "one"))), 5L)
        assertEquals(5L, repo.readLastFetchedAtMs() ?: -1L)
    }
}
