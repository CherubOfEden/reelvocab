package app.reelvocab.core.designsystem.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbParamsTest {
    @Test
    fun allOutputsStayInRangeForEveryStateAndLevel() {
        var level = 0f
        while (level <= 1f) {
            listOf(true, false).forEach { isDark ->
                OrbState.entries.forEach { state ->
                    var time = 0f
                    while (time <= 120f) {
                        val params = orbParams(state, level, time, isDark)
                        assertTrue(
                            "$state dark=$isDark level=$level time=$time scale=${params.scale}",
                            params.scale in 0.9f..1.1f,
                        )
                        assertTrue(
                            "$state dark=$isDark level=$level time=$time rim=${params.rimRotation}",
                            params.rimRotation in 0f..360f,
                        )
                        assertTrue(
                            "$state dark=$isDark level=$level time=$time glow=${params.glowAlpha}",
                            params.glowAlpha in 0f..0.91f,
                        )
                        assertTrue(
                            "$state dark=$isDark level=$level time=$time mix=${params.glowColourMix}",
                            params.glowColourMix in 0f..1f,
                        )
                        time += 0.5f
                    }
                }
            }
            level += 0.05f
        }
    }

    @Test
    fun lightGlowIsStrongerThanDark() {
        val levels = listOf(0f, 0.5f, 1f)
        val times = listOf(0f, 0.25f, 1f, 3f, 12f, 45f)
        OrbState.entries.forEach { state ->
            levels.forEach { level ->
                times.forEach { time ->
                    val light = orbParams(state, level, time, isDark = false)
                    val dark = orbParams(state, level, time, isDark = true)
                    assertTrue(
                        "$state level=$level time=$time light=${light.glowAlpha} dark=${dark.glowAlpha}",
                        light.glowAlpha > dark.glowAlpha,
                    )
                }
            }
        }
    }

    @Test
    fun sleepingIsDimmerThanIdle() {
        val levels = listOf(0f, 0.5f, 1f)
        val times = listOf(0f, 0.25f, 1f, 3f, 12f, 45f)
        levels.forEach { level ->
            times.forEach { time ->
                val sleeping = orbParams(OrbState.Sleeping, level, time)
                val idle = orbParams(OrbState.Idle, level, time)
                assertTrue(
                    "level=$level time=$time sleeping=${sleeping.glowAlpha} idle=${idle.glowAlpha}",
                    sleeping.glowAlpha < idle.glowAlpha,
                )
            }
        }
    }

    @Test
    fun listeningScaleFollowsLevelAndClamps() {
        val low = orbParams(OrbState.Listening, 0f, 0f).scale
        val mid = orbParams(OrbState.Listening, 0.5f, 0f).scale
        val high = orbParams(OrbState.Listening, 1f, 0f).scale
        assertTrue(low < mid)
        assertTrue(mid < high)
        assertEquals(high, orbParams(OrbState.Listening, 3f, 0f).scale, 0.0001f)
        assertEquals(low, orbParams(OrbState.Listening, -2f, 0f).scale, 0.0001f)
    }

    @Test
    fun idleBreathesOverSixSecondsAndRotatesOverForty() {
        val peak = orbParams(OrbState.Idle, 0f, 1.5f)
        val trough = orbParams(OrbState.Idle, 0f, 4.5f)
        assertEquals(1.03f, peak.scale, 0.001f)
        assertEquals(0.97f, trough.scale, 0.001f)
        assertEquals(9f, orbParams(OrbState.Idle, 0f, 1f).rimRotation, 0.001f)
        assertEquals(0f, orbParams(OrbState.Idle, 0f, 40f).rimRotation, 0.001f)
    }

    @Test
    fun thinkingRotatesQuicklyAndAlternatesGlowColour() {
        assertEquals(90f, orbParams(OrbState.Thinking, 0f, 0.75f).rimRotation, 0.001f)
        val gold = orbParams(OrbState.Thinking, 0f, 1f)
        val violet = orbParams(OrbState.Thinking, 0f, 3f)
        assertEquals(1f, gold.glowColourMix, 0.001f)
        assertEquals(0f, violet.glowColourMix, 0.001f)
    }

    @Test
    fun sleepingBreathesOverTwelveSecondsAndBarelyRotates() {
        val peak = orbParams(OrbState.Sleeping, 0f, 3f)
        assertEquals(1.03f, peak.scale, 0.001f)
        val rotationAfterOneSecond =
            orbParams(OrbState.Sleeping, 0f, 1f).rimRotation
        assertTrue(rotationAfterOneSecond < 5f)
    }

    @Test
    fun successPulsesToFortyPercentThenReturnsToIdle() {
        val start = orbParams(OrbState.Success, 0f, 0f)
        val peak = orbParams(OrbState.Success, 0f, 0.25f)
        val end = orbParams(OrbState.Success, 0f, 0.5f)
        val idle = orbParams(OrbState.Idle, 0f, 0.5f)
        assertEquals(0.20f, start.glowAlpha, 0.001f)
        assertTrue(peak.glowAlpha > 0.35f)
        assertTrue(peak.glowAlpha <= 0.401f)
        assertEquals(0.20f, end.glowAlpha, 0.001f)
        assertEquals(
            orbParams(OrbState.Idle, 0f, 0.75f),
            orbParams(OrbState.Success, 0f, 0.75f),
        )
    }

    @Test
    fun invalidTimeAndLevelStaySafe() {
        val params = orbParams(
            state = OrbState.Listening,
            level = Float.NaN,
            timeSeconds = -10f,
        )
        assertTrue(params.scale in 0.9f..1.1f)
        assertTrue(params.rimRotation in 0f..360f)
        assertTrue(params.glowAlpha in 0f..0.91f)
        assertTrue(params.glowColourMix in 0f..1f)
    }
}
