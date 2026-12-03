package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.sim.mna.component.Component
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.VoltageSource
import mods.eln.sixnode.protection.OvercurrentRelayDescriptor
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.sixnode.protection.OvercurrentRelayLogic
import mods.eln.utility.DistributionKind
import mods.eln.utility.DistributionPoleElement
import mods.eln.utility.DistributionPoles
import net.minecraft.core.Direction
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs

object ApsProtectionCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(Relay(false), Relay(true), CutoutService(), Indicator())

    /** Adapts relayCarriesNormalLoad and relayTripsOnAShortCircuit from the donor expansion tests. */
    private class Relay(private val fault: Boolean) : TestCase {
        private lateinit var relay: OvercurrentRelayElement
        private lateinit var load: Resistor
        private val parts = mutableListOf<Component>()
        override fun id() = if (fault) "aps_relay_trips_on_fault" else "aps_relay_carries_normal_load"

        override fun build(c: TestContext) {
            relay = c.placeSix(OvercurrentRelayDescriptor.ID, c.at(2, 1, 1)) as OvercurrentRelayElement
            load = Resistor(relay.output, null).setR(if (fault) .1 else 24.0)
            parts.add(VoltageSource("relay supply", relay.supply, null).setU(48.0))
            parts.add(load)
            parts.forEach(Eln.simulator::addElectricalComponent)
            c.check("new relay closes from the open state", relay.operate(true), "")
        }

        override fun measure(c: TestContext) {
            try {
                if (fault) {
                    c.check("overcurrent opened the native contact and latched the trip",
                        relay.logic.state == OvercurrentRelayLogic.State.LOCKED_OUT && !relay.contact.closed && load.p < 1e-7,
                        "${relay.logic.state}, ${load.p} W")
                    c.check("the donor instantaneous element records the short current",
                        relay.logic.lastTripCurrent >= 8 * relay.logic.effectivePickup, "${relay.logic.lastTripCurrent} A")
                    c.check("ordinary close does not reset the protection latch", !relay.operate(true), "")
                } else {
                    c.check("native contact carries a normal 48 V load below pickup",
                        relay.contact.closed && abs(load.p - 96.0) < .1, "${load.p} W")
                }
            } finally {
                parts.forEach { Eln.simulator.removeElectricalComponent(it); it.breakConnection() }
            }
        }
    }

    /** Adapts cutoutBlowsAndIsRefused and lockoutKeepsSwitchesOpen to native paid fuse hardware. */
    private class CutoutService : TestCase {
        override fun id() = "aps_cutout_hook_stick_and_worker_locks"
        override fun width() = 32
        override fun height() = 28
        override fun depth() = 16
        override fun floorDepth() = 16

        override fun build(c: TestContext) {
            val pos = c.at(6, 1, 7)
            val pole = c.placeByPlayer(DistributionPoles.id(DistributionKind.CUTOUT_SINGLE), pos, 0f) as DistributionPoleElement
            val fuse = pole.unit.fuses.single()
            fun worker(name: String) = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), name)).apply {
                setGameMode(GameType.SURVIVAL)
                snapTo(pos.x + .5, pos.y.toDouble(), pos.z + 1.5, 0f, 0f)
            }
            val first = worker("first-worker")
            val second = worker("second-worker")
            fun use(player: TransportTestPlayer, tool: String) {
                player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack(tool, 1))
                c.rightClick(player, pos, Direction.SOUTH, Vec3.atCenterOf(pos))
            }
            try {
                c.check("fuse responds to a fault", fuse.step(.25, 1_000.0, pole.unit.fuseAmps), "")
                pole.unit.applyContacts()
                use(first, "Hook Stick")
                c.check("a missing spare leaves the cutout blown", fuse.blown, "")
                val spare = Eln.findItemStack("20 A Pole Fuse", 1)
                first.inventory.setItem(9, spare)
                use(first, "Hook Stick")
                c.check("Hook Stick pays for and closes the rated replacement",
                    fuse.closed && !fuse.blown && fuse.rating(0.0) == 20.0 && spare.isEmpty, "")
                use(first, "Lockout Padlock")
                use(second, "Lockout Padlock")
                use(first, "Lockout Padlock")
                use(first, "Hook Stick")
                c.check("one worker cannot remove another worker's lock or close the contact", pole.lockout.isLocked && !fuse.closed, "")
                use(second, "Lockout Padlock")
                c.check("removing the last lock keeps the cutout open until deliberately switched", !pole.lockout.isLocked && !fuse.closed, "")
                use(first, "Hook Stick")
                c.check("intact paid fuse can be closed again", fuse.closed && pole.unit.contacts.single().closed, "")
            } finally {
                first.inventory.clearContent()
                second.inventory.clearContent()
            }
        }
        override fun measure(c: TestContext) {}
    }

    private class Indicator : TestCase {
        override fun id() = "aps_fault_indicator_latches_and_resets"
        override fun width() = 32
        override fun height() = 28
        override fun depth() = 16
        override fun floorDepth() = 16
        override fun build(c: TestContext) {
            val pole = c.placeByPlayer(7885, c.at(6, 1, 7), 0f) as DistributionPoleElement
            val indicator = requireNotNull(pole.faultIndicator)
            c.check("the indication hardware exposes only standard service terminals", pole.terminals().toSet() == setOf(40, 41, 42, 50), "")
            c.check("the indicator latches current above pickup", indicator.step(.05, 60.0, 120.0) && indicator.faultCurrent == 60.0, "")
            c.check("power loss does not reset the indicator", !indicator.step(31.0, 0.0, 0.0) && indicator.faultSeen, "")
            c.check("a healthy supply resets after the stable interval", indicator.step(31.0, 10.0, 120.0) && !indicator.faultSeen, "")
            indicator.step(.05, 52.0, 120.0)
        }
        override fun measure(c: TestContext) {}
    }
}
