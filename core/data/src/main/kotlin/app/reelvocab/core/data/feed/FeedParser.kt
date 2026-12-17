package app.reelvocab.core.data.feed

import java.time.OffsetDateTime
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed class FeedParseResult {
    data class Ok(val feed: FeedJson, val droppedCount: Int) : FeedParseResult()
    data class Failed(val reason: String) : FeedParseResult()
}

object FeedParser {

    private const val MAX_TOTAL_ITEMS = 500
    private const val STALE_MS = 24L * 60L * 60L * 1000L

    private const val MAX_FACT_TEXT = 220
    private const val MAX_FACT_CATEGORY = 40
    private const val MAX_TITLE = 80
    private const val MAX_HOOK = 120
    private const val MAX_ANNOUNCEMENT = 200

    private val LISTENING_VALUES = setOf("easy", "medium", "hard")
    private val HTML_TAG = Regex("<[^>]*>")
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(rawJson: String, nowMs: Long): FeedParseResult {
        if (rawJson.isBlank()) return FeedParseResult.Failed("empty")

        val feed = try {
            json.decodeFromString(FeedJson.serializer(), rawJson)
        } catch (e: SerializationException) {
            return FeedParseResult.Failed("invalid json")
        } catch (e: IllegalArgumentException) {
            return FeedParseResult.Failed("invalid json")
        }

        if (feed.version > 1) {
            return FeedParseResult.Failed("unsupported version ${feed.version}")
        }

        val originalCount = feed.facts.size + feed.recommendations.size

        val sanitizedFacts = feed.facts.mapNotNull { sanitizeFact(it) }
        val sanitizedRecommendations = feed.recommendations.mapNotNull { sanitizeRecommendation(it) }

        val (cappedFacts, cappedRecommendations) = applyCap(sanitizedFacts, sanitizedRecommendations)
        val announcement = sanitizeAnnouncement(feed.announcement, nowMs)

        val keptCount = cappedFacts.size + cappedRecommendations.size
        val droppedCount = originalCount - keptCount

        val sanitized = feed.copy(
            announcement = announcement,
            facts = cappedFacts,
            recommendations = cappedRecommendations,
        )
        return FeedParseResult.Ok(sanitized, droppedCount)
    }

    fun isStale(fetchedAtMs: Long, nowMs: Long): Boolean =
        (nowMs - fetchedAtMs) > STALE_MS

    private fun applyCap(
        facts: List<FeedFact>,
        recommendations: List<FeedRecommendation>,
    ): Pair<List<FeedFact>, List<FeedRecommendation>> {
        if (facts.size + recommendations.size <= MAX_TOTAL_ITEMS) {
            return facts to recommendations
        }
        if (facts.size >= MAX_TOTAL_ITEMS) {
            return facts.take(MAX_TOTAL_ITEMS) to emptyList()
        }
        return facts to recommendations.take(MAX_TOTAL_ITEMS - facts.size)
    }

    private fun sanitizeFact(fact: FeedFact): FeedFact? {
        val text = stripHtml(fact.text).trim()
        if (text.isBlank()) return null
        val category = fact.category?.let { stripHtml(it).trim() }
        return fact.copy(
            text = text.take(MAX_FACT_TEXT),
            category = category?.take(MAX_FACT_CATEGORY),
        )
    }

    private fun sanitizeRecommendation(rec: FeedRecommendation): FeedRecommendation? {
        val title = stripHtml(rec.title).trim()
        val hook = stripHtml(rec.hook).trim()
        if (title.isBlank() || hook.isBlank()) return null
        val genre = rec.genre?.let { stripHtml(it).trim() }
        val listening = if (rec.listening in LISTENING_VALUES) rec.listening else "medium"
        return rec.copy(
            title = title.take(MAX_TITLE),
            hook = hook.take(MAX_HOOK),
            listening = listening,
            genre = genre,
        )
    }

    private fun sanitizeAnnouncement(announcement: FeedAnnouncement?, nowMs: Long): FeedAnnouncement? {
        if (announcement == null) return null
        val text = stripHtml(announcement.text).trim()
        if (text.isBlank()) return null
        val validTo = announcement.validTo
        if (validTo != null) {
            val validToMs = parseIsoOrNull(validTo)
            if (validToMs != null && validToMs < nowMs) return null
        }
        return announcement.copy(text = text.take(MAX_ANNOUNCEMENT))
    }

    private fun stripHtml(value: String): String = HTML_TAG.replace(value, "")

    private fun parseIsoOrNull(value: String): Long? = try {
        OffsetDateTime.parse(value).toInstant().toEpochMilli()
    } catch (e: Exception) {
        null
    }
}
