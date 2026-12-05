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
    @JvmStatic fun cases(): List<TestCase> = listOf(Relay(false), Relay(true), CutoutService(), Indicator(), MountedIndicator())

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

    private class MountedIndicator : TestCase {
        override fun id() = "aps_fault_indicator_mounted_service_isolation"
        override fun width() = 22
        override fun height() = 12
        override fun depth() = 12
        override fun floorDepth() = 12
        override fun ticks() = 62
        private val components = mutableListOf<Component>()

        override fun build(c: TestContext) {
            val pos = c.at(5, 1, 5)
            val poleId = DistributionPoles.id(DistributionKind.SECONDARY)
            val pole = c.placeByPlayer(poleId, pos, 0f) as DistributionPoleElement
            val next = c.placeByPlayer(poleId, c.at(11, 1, 5), 0f) as DistributionPoleElement
            fun worker(name: String) = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), name)).apply {
                setGameMode(GameType.SURVIVAL)
                snapTo(pos.x + .5, pos.y.toDouble(), pos.z + 1.5, 0f, 0f)
            }
            val player = worker("indicator-owner")
            val visitor = worker("indicator-visitor")
            val paid = Eln.findItemStack(mods.eln.utility.PoleFaultAttachment.NAME, 2)
            player.setItemInHand(InteractionHand.MAIN_HAND, paid)
            pole.selectTerminal(40)
            c.rightClick(player, pos, Direction.SOUTH, Vec3.atCenterOf(pos))
            c.rightClick(player, pos, Direction.SOUTH, Vec3.atCenterOf(pos))
            c.check("native mounting consumes exactly one indicator and selects only L1",
                paid.count == 1 && pole.faultAttachment?.circuit == 40, "")
            val cable = mods.eln.sixnode.electricalcable.UtilityCables.all.first {
                it.sizeLabel == "2 AWG" && it.insulated && it.insulationVoltageRating == 20000.0
            }
            val grid = mods.eln.gridnode.GridLink.Companion
            check(grid.addLink(pole, next, 50, 50, cable, 18))
            val span = pole.gridLinkList.single()
            val supplyL1 = VoltageSource("indicator L1", pole.unit.services[0], null).setU(120.0)
            val supplyL2 = VoltageSource("indicator L2", pole.unit.services[1], null).setU(120.0)
            val loadL1 = Resistor(next.unit.services[0], null).setR(120.0)
            val loadL2 = Resistor(next.unit.services[1], null).setR(1.0)
            components.addAll(listOf(supplyL1, supplyL2, loadL1, loadL2))
            components.forEach(Eln.simulator::addElectricalComponent)

            fun packet(actor: TransportTestPlayer, id: Int) {
                actor.containerMenu = mods.eln.gui.ElnNodeMenu(8, actor.inventory, null, mods.eln.gui.MenuSpec.SCREEN_ONLY,
                    pole.node, pos, 0, mods.eln.gui.ElnNodeMenu.TRANSPARENT, poleId)
                pole.networkUnserialize(java.io.DataInputStream(java.io.ByteArrayInputStream(byteArrayOf(id.toByte()))), actor)
            }
            c.after(6) {
                c.check("a fault on the other conductor cannot latch the indicator or bridge the service",
                    span.currentAt(pole.unit.services[1]) > 40 && span.currentAt(pole.unit.services[0]) < 2
                        && pole.faultAttachment?.detector?.faultSeen == false, pole.telemetry().toString())
                loadL1.setR(1.0)
            }
            c.after(16) {
                c.check("the selected span current latches and exposes real SCADA measurements",
                    pole.faultAttachment?.detector?.faultSeen == true && pole.telemetry().alarm
                        && pole.telemetry().readings["indicator_circuit"] == 40.0
                        && mods.eln.sixnode.scada.ScadaDevices.supported(pole), pole.telemetry().toString())
                packet(visitor, 112)
                packet(player, 111)
                c.check("a visitor cannot remove the indicator and active pickup cannot be reset",
                    pole.faultAttachment?.detector?.faultSeen == true, "")
                packet(player, 110)
                c.check("acknowledgement retains the recorded pickup", pole.faultAttachment?.detector?.acknowledged == true, "")
                supplyL1.setU(0.0)
            }
            c.after(28) {
                val saved = net.minecraft.nbt.CompoundTag()
                pole.writeToNBT(saved)
                val recovered = mods.eln.utility.PoleFaultAttachment.read(saved.getCompoundOrEmpty("poleFaultAttachment"))
                c.check("the paid indicator retains its circuit, orientation, acknowledgement and fault across save",
                    recovered?.circuit == 40 && recovered.detector.acknowledged && recovered.detector.faultSeen
                        && recovered.facing == pole.faultAttachment?.facing && recovered.item().count == 1
                        && !pole.itemStackNBT.contains("poleFaultAttachment"), saved.toString())
                packet(player, 111)
                c.check("reset on a dead line reports de-energized with no fault", pole.telemetry().state == "de_energized"
                    && !pole.telemetry().alarm, pole.telemetry().toString())
                packet(player, 112)
                packet(player, 112)
                val count = (0 until player.inventory.containerSize).sumOf { slot ->
                    val item = player.inventory.getItem(slot)
                    if (item.item === paid.item) item.count else 0
                }
                c.check("authorized removal returns exactly one item and leaves the original circuit in place",
                    count == 2 && pole.faultAttachment == null && pole.gridLinkList.single() === span, "count=$count")
            }
        }

        override fun measure(c: TestContext) {
            components.forEach { Eln.simulator.removeElectricalComponent(it); it.breakConnection() }
        }
    }
}
