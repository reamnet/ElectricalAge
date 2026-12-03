package mods.eln.sixnode.protection

import net.minecraft.nbt.CompoundTag
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class OvercurrentRelayLogicTest {
    @Test fun inverseCurvesTripFasterAsTheFaultIncreases() {
        for (curve in listOf(TripCurve.STANDARD_INVERSE, TripCurve.VERY_INVERSE, TripCurve.EXTREMELY_INVERSE)) {
            assertEquals(Double.POSITIVE_INFINITY, curve.tripTime(1.0, .1))
            assertTrue(curve.tripTime(4.0, .1) < curve.tripTime(2.0, .1))
            assertEquals(curve.tripTime(2.0, .1) * 2.0, curve.tripTime(2.0, .2), 1e-10)
        }
        assertEquals(.4, TripCurve.DEFINITE_TIME.tripTime(2.0, .4))
    }

    @Test fun persistentFaultAllowsExactlyTheConfiguredRecloseAttemptsAcrossReload() {
        var relay = OvercurrentRelayLogic().apply {
            pickup = 10.0
            recloseShots = 3
            recloseDelay = 3.0
            close()
        }
        for (shot in 1..3) {
            relay.step(.05, -90.0, false)
            assertEquals(OvercurrentRelayLogic.State.RECLOSING, relay.state)
            relay.step(2.0, 0.0, false)
            val tag = CompoundTag().also(relay::writeToNBT)
            relay = OvercurrentRelayLogic().apply { readFromNBT(tag) }
            relay.step(.9, 0.0, false)
            assertFalse(relay.closed)
            relay.step(.11, 0.0, false)
            assertTrue(relay.closed)
            assertEquals(shot, relay.shotsUsed)
        }
        relay.step(.05, -90.0, false)
        assertEquals(OvercurrentRelayLogic.State.LOCKED_OUT, relay.state)
        assertEquals(90.0, relay.lastTripCurrent)
        relay.step(100.0, 0.0, false)
        assertFalse(relay.closed)
    }
}
