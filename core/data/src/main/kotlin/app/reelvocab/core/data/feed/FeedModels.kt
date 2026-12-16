package app.reelvocab.core.data.feed

import kotlinx.serialization.Serializable

@Serializable
data class FeedJson(
    val version: Int = 1,
    val generatedAt: String? = null,
    val announcement: FeedAnnouncement? = null,
    val facts: List<FeedFact> = emptyList(),
    val recommendations: List<FeedRecommendation> = emptyList(),
)

@Serializable
data class FeedAnnouncement(
    val id: String,
    val text: String,
    val validTo: String? = null,
)

@Serializable
data class FeedFact(
    val id: String,
    val text: String,
    val category: String? = null,
    val reviewed: Boolean = false,
)

@Serializable
data class FeedRecommendation(
    val id: String,
    val title: String,
    val year: Int,
    val hook: String,
    val listening: String = "medium",
    val genre: String? = null,
    val reviewed: Boolean = false,
)
