package app.reelvocab.core.data.home

import app.reelvocab.core.data.stats.LocalDictionarySource
import app.reelvocab.core.data.stats.WotdQuality
import app.reelvocab.core.data.stats.pickHighValue
import app.reelvocab.core.domain.model.WordClass
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class DailyWordOfTheDay(
    val word: String,
    val ipa: String?,
    val difficulty: Int?,
    val definition: String,
    val example: String?,
    val wordClass: WordClass?,
)

@Singleton
class WordOfTheDaySelector @Inject constructor(
    private val localDictionarySource: LocalDictionarySource,
    private val seenRepository: SeenRepository,
    private val homeMemoryStore: HomeMemoryStore,
) {

    suspend fun select(
        deckWordIds: Set<String>,
        studyDay: LocalDate,
        nowMs: Long,
    ): DailyWordOfTheDay? {
        val candidates = localDictionarySource.candidates(limit = 5000)
        if (candidates.isEmpty()) return null
        val blocklist = localDictionarySource.loadBlocklist()
        val recentWordIds = seenRepository.seenIds(
            SeenTypes.WORD_OF_DAY,
            DailyPick.retentionCutoff(nowMs),
        )
        val savedWordId = homeMemoryStore.read(studyDay).wordOfDayId
        val saved = savedWordId?.let { id ->
            candidates.firstOrNull { it.word.equals(id, ignoreCase = true) }
        }
        val picked = saved ?: pickHighValue(
            candidates,
            deckWordIds,
            recentWordIds,
            blocklist,
            studyDay,
            0L,
        ) ?: return null
        if (saved == null) {
            val wordId = picked.word.lowercase()
            seenRepository.markSeen(wordId, SeenTypes.WORD_OF_DAY, nowMs)
            homeMemoryStore.saveWordOfDay(studyDay, wordId)
        }
        val senses = localDictionarySource.sensesFor(picked.word)
        val allowedSenses = senses.filterNot { WotdQuality.isBlockedSense(it.definition) }
        val chosenSense = allowedSenses.firstOrNull { !it.example.isNullOrBlank() }
            ?: WotdQuality.pickSense(senses)
            ?: return null
        return DailyWordOfTheDay(
            word = picked.word,
            ipa = picked.ipa,
            difficulty = picked.difficulty,
            definition = chosenSense.definition,
            example = chosenSense.example?.trim()?.takeIf { it.isNotEmpty() },
            wordClass = chosenSense.wordClass,
        )
    }
}
