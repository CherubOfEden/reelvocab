package app.reelvocab.core.data.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReminderPromptStateTest {

    @Test
    fun `dismiss hides the prompt for seven days and for good after three dismissals`() {
        val start = 1_000L
        val first = ReminderPromptState().dismiss(start)
        assertTrue(first.hiddenAt(start))
        assertTrue(first.hiddenAt(start + REMINDER_PROMPT_COOLDOWN_MS - 1))
        assertFalse(first.hiddenAt(start + REMINDER_PROMPT_COOLDOWN_MS))

        val second = first.dismiss(start + REMINDER_PROMPT_COOLDOWN_MS + 1)
        assertFalse(second.dismissedForGood)

        val third = second.dismiss(start + 2 * REMINDER_PROMPT_COOLDOWN_MS + 2)
        assertTrue(third.dismissedForGood)
        assertTrue(third.hiddenAt(Long.MAX_VALUE))
    }
}
