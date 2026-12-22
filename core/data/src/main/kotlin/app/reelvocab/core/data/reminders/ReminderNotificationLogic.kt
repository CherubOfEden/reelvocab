package app.reelvocab.core.data.reminders

import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.NewCard

enum class ReminderNotificationType(
    val notificationId: Int,
    val historyType: String,
) {
    Daily(8401, ReminderHistoryType.DAILY),
    Due(8402, ReminderHistoryType.DUE),
    Suggestion(8403, ReminderHistoryType.SUGGESTION),
}

enum class DailySummaryTitleStyle { Count, Waiting, FewMinutes, Ready }

fun reminderReviewMinutes(dueCount: Int): Int {
    if (dueCount <= 0) return 0
    return ((dueCount * 8L + 59L) / 60L).toInt().coerceIn(1, 20)
}

fun dailySummaryTitleStyle(studyDayEpochDay: Long): DailySummaryTitleStyle {
    val index = Math.floorMod(studyDayEpochDay, DailySummaryTitleStyle.entries.size.toLong()).toInt()
    return DailySummaryTitleStyle.entries[index]
}

fun suggestedWordToNewCard(entry: DictionaryEntry): NewCard {
    val sense = entry.senses.firstOrNull()
    val definition = sense?.definition?.replace(Regex("\\s+"), " ")?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: entry.lemma
    val example = sense?.allExamples?.firstOrNull()
        ?.replace(Regex("\\s+"), " ")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return NewCard(
        headword = entry.lemma,
        meaning = definition,
        example = example,
        ipa = entry.ipa,
        wordClass = entry.wordClass,
        contextLine = example,
        sourceTitle = "Daily reminder",
        tags = listOf("reminder"),
    )
}
