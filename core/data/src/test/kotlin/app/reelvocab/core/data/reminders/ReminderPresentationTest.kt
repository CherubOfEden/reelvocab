package app.reelvocab.core.data.reminders

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderPresentationTest {

    @Test
    fun unlockedAndPermitted_showsOverlay() {
        assertEquals(
            ReminderPresentation.Overlay,
            reminderPresentation(keyguardLocked = false, canDrawOverlays = true),
        )
    }

    @Test
    fun lockedAndPermitted_showsNotification() {
        assertEquals(
            ReminderPresentation.Notification,
            reminderPresentation(keyguardLocked = true, canDrawOverlays = true),
        )
    }

    @Test
    fun unlockedAndNotPermitted_showsNotification() {
        assertEquals(
            ReminderPresentation.Notification,
            reminderPresentation(keyguardLocked = false, canDrawOverlays = false),
        )
    }

    @Test
    fun lockedAndNotPermitted_showsNotification() {
        assertEquals(
            ReminderPresentation.Notification,
            reminderPresentation(keyguardLocked = true, canDrawOverlays = false),
        )
    }
}
