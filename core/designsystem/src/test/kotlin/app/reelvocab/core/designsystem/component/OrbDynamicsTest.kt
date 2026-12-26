package app.reelvocab.core.designsystem.component

import org.junit.Assert.assertTrue
import org.junit.Test

class OrbDynamicsTest {
    @Test
    fun allOutputsStayInRangeForEveryStateAndLevel() {
        var level = 0f
        while (level <= 1f) {
            OrbState.entries.forEach { state ->
                val dynamics = orbDynamics(state, level)
                assertTrue(
                    "$state level=$level speed=${dynamics.speed}",
                    dynamics.speed.isFinite() && dynamics.speed > 0f,
                )
                assertTrue(
                    "$state level=$level energy=${dynamics.energy}",
                    dynamics.energy in 0f..1f,
                )
                assertTrue(
                    "$state level=$level dim=${dynamics.dim}",
                    dynamics.dim in 0f..1f,
                )
            }
            level += 0.05f
        }
    }

    @Test
    fun sleepingIsCalmerAndDimmerThanIdle() {
        val idle = orbDynamics(OrbState.Idle, 0f)
        val sleeping = orbDynamics(OrbState.Sleeping, 0f)
        assertTrue(sleeping.energy < idle.energy)
        assertTrue(sleeping.speed < idle.speed)
        assertTrue(sleeping.dim < idle.dim)
    }

    @Test
    fun listeningEnergyIncreasesWithLevel() {
        val low = orbDynamics(OrbState.Listening, 0f).energy
        val mid = orbDynamics(OrbState.Listening, 0.5f).energy
        val high = orbDynamics(OrbState.Listening, 1f).energy
        assertTrue(low < mid)
        assertTrue(mid < high)
    }
}
