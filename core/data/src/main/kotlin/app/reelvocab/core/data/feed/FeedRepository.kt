package app.reelvocab.core.data.feed

import app.reelvocab.core.data.db.FeedItemDao
import app.reelvocab.core.data.db.FeedItemEntity
import java.time.OffsetDateTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class FeedRepository @Inject constructor(
    private val dao: FeedItemDao,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun readCachedFeed(): FeedJson? {
        val rows = dao.readAll()
        if (rows.isEmpty()) return null

        var announcement: FeedAnnouncement? = null
        val facts = mutableListOf<FeedFact>()
        val recommendations = mutableListOf<FeedRecommendation>()

        for (row in rows) {
            when (row.itemType) {
                TYPE_ANNOUNCEMENT ->
                    announcement = json.decodeFromString(FeedAnnouncement.serializer(), row.payloadJson)
                TYPE_FACT ->
                    facts += json.decodeFromString(FeedFact.serializer(), row.payloadJson)
                TYPE_RECOMMENDATION ->
                    recommendations += json.decodeFromString(FeedRecommendation.serializer(), row.payloadJson)
            }
        }

        return FeedJson(
            announcement = announcement,
            facts = facts,
            recommendations = recommendations,
        )
    }

    suspend fun replaceCache(feed: FeedJson, fetchedAtMs: Long) {
        val rows = buildList {
            feed.announcement?.let { announcement ->
                add(
                    FeedItemEntity(
                        itemType = TYPE_ANNOUNCEMENT,
                        itemId = announcement.id,
                        payloadJson = json.encodeToString(FeedAnnouncement.serializer(), announcement),
                        fetchedAtMs = fetchedAtMs,
                        validFromMs = fetchedAtMs,
                        validToMs = validToMsOf(announcement.validTo),
                    ),
                )
            }
            feed.facts.forEach { fact ->
                add(
                    FeedItemEntity(
                        itemType = TYPE_FACT,
                        itemId = fact.id,
                        payloadJson = json.encodeToString(FeedFact.serializer(), fact),
                        fetchedAtMs = fetchedAtMs,
                        validFromMs = fetchedAtMs,
                        validToMs = null,
                    ),
                )
            }
            feed.recommendations.forEach { recommendation ->
                add(
                    FeedItemEntity(
                        itemType = TYPE_RECOMMENDATION,
                        itemId = recommendation.id,
                        payloadJson = json.encodeToString(FeedRecommendation.serializer(), recommendation),
                        fetchedAtMs = fetchedAtMs,
                        validFromMs = fetchedAtMs,
                        validToMs = null,
                    ),
                )
            }
        }
        dao.replaceAll(rows)
    }

    suspend fun readLastFetchedAtMs(): Long? = dao.readLastFetchedAtMs()

    suspend fun clear() = dao.clear()

    private fun validToMsOf(validTo: String?): Long? {
        if (validTo == null) return null
        return try {
            OffsetDateTime.parse(validTo).toInstant().toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }

    private companion object {
        const val TYPE_ANNOUNCEMENT = "announcement"
        const val TYPE_FACT = "fact"
        const val TYPE_RECOMMENDATION = "recommendation"
    }
}
