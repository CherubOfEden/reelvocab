package app.reelvocab.core.data.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideStateTest {

    @Test
    fun `advance walks every step then completes`() {
        var state = GuideState()
        assertEquals(GuideStep.Menu, state.currentStep)

        GuideStep.entries.dropLast(1).forEach { step ->
            assertEquals(step, state.currentStep)
            state = state.advance()
        }

        assertEquals(GuideStep.FirstCapture, state.currentStep)
        assertFalse(state.completed)

        state = state.advance()
        assertTrue(state.completed)
        assertFalse(state.skipped)
        assertEquals(state, state.advance())
    }

    @Test
    fun `skip at any step marks skipped and blocks advance`() {
        GuideStep.entries.forEach { step ->
            val state = GuideState(currentStep = step)
            val skipped = state.skip()

            assertTrue(skipped.skipped)
            assertFalse(skipped.completed)
            assertEquals(state.currentStep, skipped.currentStep)
            assertEquals(skipped, skipped.advance())
        }
    }

    @Test
    fun `persisted state resumes the same step after process death`() {
        val saved = GuideState(
            currentStep = GuideStep.Bell,
            completed = false,
            skipped = true,
        )

        val restored = GuideState.fromPersisted(
            step = saved.currentStep.name,
            completed = saved.completed,
            skipped = saved.skipped,
        )

        assertEquals(saved, restored)
        assertEquals(GuideStep.Menu, GuideState.fromPersisted("missing", false, false).currentStep)
    }

    @Test
    fun `replay resets step completed and skipped`() {
        val finished = GuideState(
            currentStep = GuideStep.FirstCapture,
            completed = true,
            skipped = true,
        )

        assertEquals(GuideState(), finished.replay())
    }

    @Test
    fun `new user requires an empty deck and an empty vault`() {
        assertTrue(isNewUserForGuide(deckCount = 0, vaultCount = 0))
        assertFalse(isNewUserForGuide(deckCount = 1, vaultCount = 0))
        assertFalse(isNewUserForGuide(deckCount = 0, vaultCount = 1))
        assertFalse(isNewUserForGuide(deckCount = 1, vaultCount = 1))
    }
}
