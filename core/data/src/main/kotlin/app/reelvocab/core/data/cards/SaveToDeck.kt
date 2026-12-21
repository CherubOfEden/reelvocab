package app.reelvocab.core.data.cards

import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.NewCard
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SaveToDeck @Inject constructor(
    private val cardRepository: CardRepository,
) {
    suspend operator fun invoke(card: NewCard): Long? {
        if (cardRepository.hasHeadword(card.headword)) return null
        return cardRepository.addCard(card)
    }
}
