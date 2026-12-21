package app.reelvocab.feature.today.home

import app.reelvocab.core.domain.model.WordClass

data class WordOfDayUi(
    val word: String,
    val level: String?,
    val ipa: String?,
    val definition: String?,
    val isSaved: Boolean,
    val example: String? = null,
    val wordClass: WordClass? = null,
)

data class CinemaCardUi(
    val kind: CinemaCardKind,
    val title: String,
    val subtitle: String,
    val body: String,
    val listeningPill: String?,
)

fun difficultyToLevel(difficulty: Int?): String? = when (difficulty) {
    1 -> "A2"
    2 -> "B1"
    3 -> "B2"
    4 -> "C1"
    5 -> "C2"
    else -> null
}
