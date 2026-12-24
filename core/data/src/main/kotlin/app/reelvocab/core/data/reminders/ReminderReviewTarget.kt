package app.reelvocab.core.data.reminders

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderReviewTarget @Inject constructor() {
    @Volatile
    private var pendingCardId: Long? = null

    fun set(cardId: Long) {
        pendingCardId = cardId
    }

    fun consume(): Long? {
        val value = pendingCardId
        pendingCardId = null
        return value
    }
}
