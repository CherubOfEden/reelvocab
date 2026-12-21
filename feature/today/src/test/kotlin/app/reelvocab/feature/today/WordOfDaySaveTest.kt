package app.reelvocab.feature.today

import app.reelvocab.core.domain.model.WordClass
import app.reelvocab.feature.today.home.WordOfDayUi
import org.junit.Assert.assertEquals
import org.junit.Test

class WordOfDaySaveTest {

    @Test
    fun wordOfDay_toNewCard_keepsDictionaryFieldsAndSourceMetadata() {
        val word = WordOfDayUi(
            word = "consider",
            level = "C1",
            ipa = "/kənˈsɪdə/",
            definition = "think carefully about something",
            isSaved = false,
            example = "Consider the options.",
            wordClass = WordClass.Verb,
        )

        val card = word.toNewCard()

        assertEquals("consider", card.headword)
        assertEquals("think carefully about something", card.meaning)
        assertEquals("Consider the options.", card.example)
        assertEquals("/kənˈsɪdə/", card.ipa)
        assertEquals(WordClass.Verb, card.wordClass)
        assertEquals("Word of the Day", card.sourceTitle)
        assertEquals(listOf("word-of-day"), card.tags)
    }
}
