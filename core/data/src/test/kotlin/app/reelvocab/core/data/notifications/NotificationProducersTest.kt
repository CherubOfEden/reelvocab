package app.reelvocab.core.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationProducersTest {

    @Test
    fun `no notifications when nothing is due and streak is safe`() {
        val triggered = NotificationProducers.triggered(
            dueCount = 0,
            streak = 2,
            reviewedToday = 0,
            currentHourLocal = 20,
        )

        assertEquals(emptyList<NotificationType>(), triggered)
    }

    @Test
    fun `words due is triggered when words are waiting`() {
        val triggered = NotificationProducers.triggered(
            dueCount = 3,
            streak = 0,
            reviewedToday = 0,
            currentHourLocal = 8,
        )

        assertEquals(listOf(NotificationType.WordsDue), triggered)
    }

    @Test
    fun `streak at risk is triggered in the evening when a streak is at least three days`() {
        assertEquals(
            listOf(NotificationType.StreakAtRisk),
            NotificationProducers.triggered(0, 3, 0, 18),
        )
        assertEquals(
            listOf(NotificationType.StreakAtRisk),
            NotificationProducers.triggered(0, 8, 0, 21),
        )
        assertEquals(
            emptyList<NotificationType>(),
            NotificationProducers.triggered(0, 3, 0, 17),
        )
        assertEquals(
            emptyList<NotificationType>(),
            NotificationProducers.triggered(0, 3, 1, 20),
        )
    }

    @Test
    fun `both producers trigger together independently`() {
        val triggered = NotificationProducers.triggered(
            dueCount = 4,
            streak = 5,
            reviewedToday = 0,
            currentHourLocal = 19,
        )

        assertEquals(
            listOf(NotificationType.WordsDue, NotificationType.StreakAtRisk),
            triggered,
        )
    }
}
