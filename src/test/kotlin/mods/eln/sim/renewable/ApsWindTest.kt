// Adapted from donor ExpansionLogicTest.kt at aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.sim.renewable

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertTrue

class ApsWindTest {
    @Test
    fun rotorPeaksNearTheBetzLimit() {
        val best = (10..150).maxOf { RotorAerodynamics.powerCoefficient(it / 10.0, 0.0) }
        assertTrue(best in 0.44..0.5)
        assertTrue(best < 16.0 / 27)
        val atOptimum = RotorAerodynamics.powerCoefficient(RotorAerodynamics.OPTIMAL_TIP_SPEED_RATIO, 0.0)
        assertTrue(atOptimum > 0.95 * best)
        // Pitching the blades sheds power.
        assertTrue(RotorAerodynamics.powerCoefficient(8.1, 10.0) < atOptimum * 0.7)
        assertTrue(RotorAerodynamics.powerCoefficient(8.1, 90.0) < 0.01)
    }
}
