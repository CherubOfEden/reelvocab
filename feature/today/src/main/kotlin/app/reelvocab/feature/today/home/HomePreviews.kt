package app.reelvocab.feature.today.home

const val PREVIEW_LIMIT = 3
const val PREVIEW_MEANING_MAX_CHARS = 72

enum class PreviewAccent {
    Gold,
    Teal,
    Rose,
    Violet,
}

data class PreviewCard(
    val id: Long,
    val word: String,
    val meaning: String,
)

data class PreviewRow(
    val id: Long,
    val word: String,
    val meaning: String,
    val fullMeaning: String,
    val accent: PreviewAccent,
)

data class PreviewRows(
    val rows: List<PreviewRow>,
    val moreCount: Int,
)

fun previewRows(
    cards: List<PreviewCard>,
    limit: Int = PREVIEW_LIMIT,
    totalCount: Int = cards.size,
): PreviewRows {
    val safeLimit = limit.coerceAtLeast(0)
    val rows = cards.take(safeLimit).mapIndexed { index, card ->
        PreviewRow(
            id = card.id,
            word = card.word,
            meaning = truncateMeaning(card.meaning),
            fullMeaning = card.meaning,
            accent = PreviewAccent.entries[index % PreviewAccent.entries.size],
        )
    }
    val moreCount = (totalCount - rows.size).coerceAtLeast(0)
    return PreviewRows(rows = rows, moreCount = moreCount)
}

private fun truncateMeaning(meaning: String): String {
    val trimmed = meaning.trim()
    if (trimmed.length <= PREVIEW_MEANING_MAX_CHARS) return trimmed
    return trimmed.take(PREVIEW_MEANING_MAX_CHARS - 1).trimEnd() + "\u2026"
}
