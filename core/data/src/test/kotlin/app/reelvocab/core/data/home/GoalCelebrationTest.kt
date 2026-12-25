package app.reelvocab.core.data.home

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalCelebrationTest {
    private val day = LocalDate.of(2026, 12, 25)

    @Test
    fun celebratesFirstTimeGoalReached() {
        assertTrue(shouldCelebrateGoal(10, 10, day, null))
        assertTrue(shouldCelebrateGoal(12, 10, day, null))
    }

    @Test
    fun doesNotCelebrateBeforeGoal() {
        assertFalse(shouldCelebrateGoal(9, 10, day, null))
        assertFalse(goalReached(9, 10))
    }

    @Test
    fun celebratesOncePerStudyDay() {
        assertFalse(shouldCelebrateGoal(10, 10, day, day))
        assertTrue(shouldCelebrateGoal(10, 10, day.plusDays(1), day))
    }

    @Test
    fun zeroGoalNeverCelebrates() {
        assertFalse(goalReached(5, 0))
        assertFalse(shouldCelebrateGoal(5, 0, day, null))
    }
}
