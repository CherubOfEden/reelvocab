package app.reelvocab.core.data.guide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideStateTest {

    @Test
    fun `advance walks every available step then completes`() {
        var state = GuideState()
        val steps = guideSteps()
        assertEquals(GuideStep.Bubble, state.currentStep)
        assertEquals(
            listOf(
                GuideStep.Bubble,
                GuideStep.Alarm,
                GuideStep.Bell,
                GuideStep.Reminders,
                GuideStep.Final,
            ),
            steps,
        )

        steps.dropLast(1).forEach { step ->
            assertEquals(step, state.currentStep)
            state = state.advance()
        }

        assertEquals(GuideStep.Final, state.currentStep)
        assertFalse(state.completed)

        state = state.advance()
        assertTrue(state.completed)
        assertFalse(state.skipped)
        assertEquals(state, state.advance())
    }

    @Test
    fun `reminders step is skipped while unavailable`() {
        assertEquals(4, guideSteps(remindersAvailable = false).size)
        assertFalse(GuideStep.Reminders in guideSteps(remindersAvailable = false))
        assertEquals(
            GuideStep.Final,
            GuideState(currentStep = GuideStep.Bell).advance(remindersAvailable = false).currentStep,
        )
        assertEquals(
            GuideStep.Final,
            GuideState.fromPersisted("Reminders", false, false, false).currentStep,
        )
    }

    @Test
    fun `reminders step is included in sequence when available`() {
        assertEquals(5, guideSteps().size)
        assertEquals(5, guideSteps(remindersAvailable = true).size)
        assertEquals(GuideStep.Reminders, GuideState().advance().advance().advance().currentStep)
        assertEquals(
            GuideStep.Reminders,
            GuideState(currentStep = GuideStep.Bell).advance(remindersAvailable = true).currentStep,
        )
        assertEquals(
            GuideStep.Final,
            GuideState(currentStep = GuideStep.Reminders).advance(remindersAvailable = true).currentStep,
        )
        assertEquals(
            GuideStep.Reminders,
            GuideState.fromPersisted("Reminders", false, false, true).currentStep,
        )
    }

    @Test
    fun `skip at any step marks skipped and blocks advance`() {
        GuideStep.entries.forEach { step ->
            val state = GuideState(currentStep = step)
            val skipped = state.skip()

            assertTrue(skipped.skipped)
            assertFalse(skipped.completed)
            assertEquals(state.currentStep, skipped.currentStep)
            assertEquals(skipped, skipped.advance(remindersAvailable = true))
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
        assertEquals(GuideStep.Bubble, GuideState.fromPersisted("missing", false, false).currentStep)
    }

    @Test
    fun `replay resets step completed and skipped`() {
        val finished = GuideState(
            currentStep = GuideStep.Final,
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
