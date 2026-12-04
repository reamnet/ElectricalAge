// Donor ExpansionLogicTest.breakersTripLikeTypeB, aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.utility.distribution

import net.minecraft.nbt.CompoundTag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class BreakerBoxLogicTest {
    @Test
    fun breakersTripLikeTypeB() {
        val box = BreakerBoxLogic(lines = 8)
        val rated = box.ratedCurrent(0)
        assertEquals(16.0, rated, 1e-9)
        // At 1.1 times its rating it holds for good.
        repeat(20 * 600) { assertFalse(box.step(0, 1.1 * rated, 0.05)) }
        // Twice its rating: trips after a few seconds, not at once.
        var t = 0.0
        while (!box.step(1, 2 * rated, 0.05)) t += 0.05
        assertEquals(box.tripTime(2.0), t, 0.1)
        assertTrue(t in 2.5..4.0, "tripped after $t s")
        // Any overload trips within about five seconds.
        val small = BreakerBoxLogic(lines = 8)
        t = 0.0
        while (!small.step(0, 1.15 * rated, 0.05)) t += 0.05
        assertTrue(t in 4.0..5.1, "a small overload tripped after $t s")
        // A short circuit: the first step.
        assertTrue(box.step(2, 20 * rated, 0.05))
        assertEquals(BreakerBoxLogic.State.TRIPPED, box.state[2])
        // Switching it on again resets it; the others were not touched.
        box.toggle(2)
        assertEquals(BreakerBoxLogic.State.ON, box.state[2])
        assertEquals(BreakerBoxLogic.State.ON, box.state[3])
        box.cycleRating(3, false)
        assertEquals(13.0, box.ratedCurrent(3), 1e-9)
        repeat(BreakerBoxLogic.DEFAULT_RATINGS.size) { box.cycleRating(4, true) }
        assertEquals(16.0, box.ratedCurrent(4), 1e-9)
    }

    @Test
    fun upstreamMagneticDelayLetsDownstreamOpenFirst() {
        val upstream = BreakerBoxLogic(lines = 1, instantDelay = .2, tripTimeScale = 3.0)
        val downstream = BreakerBoxLogic(lines = 1, instantDelay = .1, tripTimeScale = 2.0)
        repeat(3) {
            assertFalse(upstream.step(0, 100.0, .05))
            downstream.step(0, 100.0, .05)
        }
        assertFalse(downstream.closed(0))
        repeat(40) { assertFalse(upstream.step(0, 0.0, .05)) }
        val saved = CompoundTag().also { downstream.writeToNBT(it) }
        val copy = BreakerBoxLogic(lines = 1).also { it.readFromNBT(saved) }
        assertEquals(BreakerBoxLogic.State.TRIPPED, copy.state[0])
        assertEquals(downstream.ratedCurrent(0), copy.ratedCurrent(0))
    }
}
