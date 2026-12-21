package app.reelvocab.core.data.cards

import app.reelvocab.core.domain.model.Card
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.NewCard
import app.reelvocab.core.domain.model.WordClass
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SaveToDeckTest {

    private class FakeCardRepository : CardRepository {
        val saved = mutableListOf<NewCard>()
        private val count = MutableStateFlow(0)

        override fun observeCards(): Flow<List<Card>> = flowOf(emptyList())

        override fun observeCount(): Flow<Int> = count

        override suspend fun addCard(card: NewCard): Long {
            saved += card
            count.value = saved.size
            return saved.size.toLong()
        }

        override suspend fun hasHeadword(headword: String): Boolean =
            saved.any { it.headword.equals(headword.trim(), ignoreCase = true) }

        override suspend fun deleteCard(id: Long) = Unit

        override suspend fun updateTags(cardId: Long, tags: List<String>) = Unit

        override suspend fun setFavorite(cardId: Long, favorite: Boolean) = Unit
    }

    @Test
    fun save_preservesAllWordOfDayFields() = runBlocking {
        val repository = FakeCardRepository()
        val useCase = SaveToDeck(repository)
        val card = NewCard(
            headword = "consider",
            meaning = "think carefully about something",
            example = "Consider the options.",
            ipa = "/kənˈsɪdə/",
            wordClass = WordClass.Verb,
            sourceTitle = "Word of the Day",
            tags = listOf("word-of-day"),
        )

        val id = useCase(card)

        assertNotNull(id)
        val saved = repository.saved.single()
        assertEquals("consider", saved.headword)
        assertEquals("think carefully about something", saved.meaning)
        assertEquals("Consider the options.", saved.example)
        assertEquals("/kənˈsɪdə/", saved.ipa)
        assertEquals(WordClass.Verb, saved.wordClass)
        assertEquals("Word of the Day", saved.sourceTitle)
        assertEquals(listOf("word-of-day"), saved.tags)
    }

    @Test
    fun saveTwice_doesNotDuplicateHeadword() = runBlocking {
        val repository = FakeCardRepository()
        val useCase = SaveToDeck(repository)
        val card = NewCard(headword = "ephemeral", meaning = "lasting briefly")

        assertNotNull(useCase(card))
        assertNull(useCase(card.copy(headword = "EPHEMERAL")))
        assertEquals(1, repository.saved.size)
    }
}
