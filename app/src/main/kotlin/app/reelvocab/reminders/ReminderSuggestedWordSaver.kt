package app.reelvocab.reminders

import app.reelvocab.core.data.reminders.suggestedWordToNewCard
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.DictionaryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class ReminderSuggestedWordSaver @Inject constructor(
    private val cards: CardRepository,
    private val dictionary: DictionaryRepository,
) {
    private val mutex = Mutex()

    suspend fun save(wordId: String): Long? = mutex.withLock {
        val key = wordId.trim()
        if (key.isEmpty()) return@withLock null

        val existing = cards.observeCards().first()
            .firstOrNull { it.headword.equals(key, ignoreCase = true) }
        if (existing != null) return@withLock existing.id

        val entry = runCatching { dictionary.lookupLocal(key) }.getOrNull()
            ?: return@withLock null
        cards.addCard(suggestedWordToNewCard(entry))
    }
}
