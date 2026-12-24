package app.reelvocab.core.data.notifications

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationTargetTest {

    @Test
    fun `known deep links map to their destinations`() {
        assertEquals(NotificationTarget.Review, notificationTarget("reelvocab://review"))
        assertEquals(NotificationTarget.Reminders, notificationTarget("reelvocab://reminders"))
        assertEquals(NotificationTarget.Settings, notificationTarget("reelvocab://settings"))
        assertEquals(NotificationTarget.Review, notificationTarget(" REELVOCAB://REVIEW "))
    }

    @Test
    fun `unknown or missing deep links do not navigate`() {
        assertEquals(NotificationTarget.None, notificationTarget(null))
        assertEquals(NotificationTarget.None, notificationTarget(""))
        assertEquals(NotificationTarget.None, notificationTarget("reelvocab://unknown"))
    }
}
