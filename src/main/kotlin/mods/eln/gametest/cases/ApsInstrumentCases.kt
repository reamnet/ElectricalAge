package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.gridnode.GridLink
import mods.eln.gridnode.OverheadCableItem
import mods.eln.item.GridMap
import mods.eln.item.ThermalCamera
import mods.eln.network.ServerPacketHandler
import mods.eln.sim.PhysicalConstant
import mods.eln.sim.mna.component.Component
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.VoltageSource
import mods.eln.sixnode.oscilloscope.OscilloscopeElement
import mods.eln.sixnode.panelmeter.PanelMeterElement
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.transparentnode.industrial.ScadaElement
import mods.eln.transparentnode.industrial.ScadaLink
import mods.eln.utility.DistributionKind
import mods.eln.utility.DistributionPoleElement
import mods.eln.utility.DistributionPoles
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import java.io.ByteArrayOutputStream
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID
import kotlin.math.abs

object ApsInstrumentCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(Meters(), Survey(), Console())

    /** Native loaded fixtures extend the donor oscilloscopeRecordsAVoltage case to both channels and panel meters. */
    private class Meters : TestCase {
        private lateinit var scope: OscilloscopeElement
        private lateinit var voltmeter: PanelMeterElement
        private lateinit var ammeter: PanelMeterElement
        private val components = mutableListOf<Component>()
        override fun id() = "aps_diagnostic_meters_read_real_circuits"

        override fun build(c: TestContext) {
            scope = c.placeSix(5248, c.at(1, 1, 1)) as OscilloscopeElement
            voltmeter = c.placeSix(5504, c.at(3, 1, 1)) as PanelMeterElement
            ammeter = c.placeSix(5505, c.at(5, 1, 1)) as PanelMeterElement
            components.addAll(listOf(VoltageSource("scope A", scope.probe1, null).setU(42.0),
                VoltageSource("scope B", scope.probe2, null).setU(-15.0),
                VoltageSource("panel voltage", voltmeter.aLoad, null).setU(230.0),
                VoltageSource("panel current", ammeter.aLoad, null).setU(48.0),
                Resistor(ammeter.bLoad, null).setR(8.0)))
            components.forEach(Eln.simulator::addElectricalComponent)
        }
        override fun measure(c: TestContext) {
            try {
                val count = scope.trace.count
                c.check("scope records both signed voltages and independent scales", count > 4 &&
                    abs(scope.trace.get(0, count - 1) - 42) < .01 && abs(scope.trace.get(1, count - 1) + 15) < .01 &&
                    scope.trace.scale(0) == 50.0 && scope.trace.scale(1) == 20.0, "$count points")
                c.check("voltmeter reads the connected line", abs(voltmeter.reading - 230) < .01, "${voltmeter.reading} V")
                c.check("series ammeter reports measured current", abs(ammeter.reading - 6) < .01, "${ammeter.reading} A")
                c.check("typed data uses the same circuit measurements", ammeter.telemetry().readings["current_a"] == ammeter.reading &&
                    scope.telemetry().readings["channel_2_v"] == scope.probe2.u, "")
            } finally {
                components.forEach { Eln.simulator.removeElectricalComponent(it); it.breakConnection() }
            }
        }
    }

    /** Donor labelGunLabelsParts assertions with the 26.3 item packet, native click and survey lookup. */
    private class Survey : TestCase {
        override fun id() = "aps_labels_grid_survey_and_thermal_reading"
        override fun width() = 32
        override fun height() = 28
        override fun depth() = 16
        override fun floorDepth() = 16

        override fun build(c: TestContext) {
            val id = DistributionPoles.id(DistributionKind.THREE)
            val at = c.at(6, 1, 7)
            val remote = c.at(20, 1, 7)
            val a = c.placeByPlayer(id, at, 0f) as DistributionPoleElement
            val b = c.placeByPlayer(id, remote, 180f) as DistributionPoleElement
            GridLink.addBareLink(a, b, 52, 52, OverheadCableItem.make(3, 60))
            val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "survey-operator"))
            player.setGameMode(GameType.SURVIVAL)
            player.snapTo(at.x + .5, at.y.toDouble(), at.z + 1.5, 0f, 0f)
            val gun = Eln.findItemStack("Label Gun", 1)
            val paper = ItemStack(Items.PAPER, 2)
            player.inventory.setItem(9, paper)
            fun sendLabel(label: String) {
                val bytes = ByteArrayOutputStream()
                DataOutputStream(bytes).use { it.writeByte(Eln.packetLabelGunText.toInt()); it.writeUTF(label) }
                ServerPacketHandler.handle(bytes.toByteArray(), player)
            }
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, gun)
                sendLabel("  Workshop Supply  ")
                repeat(2) { c.rightClick(player, at, Direction.SOUTH, Vec3.atCenterOf(at)) }
                c.check("editing and labeling pays one sheet and repeated identical clicks are free", a.label == "Workshop Supply" && paper.count == 1, a.label)
                val tag = CompoundTag().also(a::writeToNBT)
                c.check("the applied label is persisted", tag.getStringOr("apsLabel", "") == a.label, "")
                val survey = GridMap.sample(player, c.level())
                val point = survey.points.indexOfFirst { it.x == at.x && it.z == at.z }
                val other = survey.points.indexOfFirst { it.x == remote.x && it.z == remote.z }
                c.check("survey names the actual native endpoints and projects the paid link once", point >= 0 && other >= 0 &&
                    survey.points[point].name == a.label && survey.links.count { setOf(it.a, it.b) == setOf(point, other) } == 1, "")
                sendLabel("")
                c.rightClick(player, at, Direction.SOUTH, Vec3.atCenterOf(at))
                c.check("removing the label does not consume another sheet", a.label.isEmpty() && paper.count == 1, "")
            } finally { player.inventory.clearContent() }

            val position = c.at(6, 1, 4)
            val thermal = c.placeSix(Ids.six("Copper Thermal Cable"), position)
            val heat = thermal.thermalLoadList.first()
            heat.Tc = 65.0
            c.check("camera uses the hottest actual cable load on the destination temperature scale",
                ThermalCamera.hottest(thermal.sixNode) == 65.0 + PhysicalConstant.Tamb, "")
            c.check("thermal palette maps the measured range", ThermalCamera.color(0f) != ThermalCamera.color(1f), "")
        }
        override fun measure(c: TestContext) {}
    }

    private class Console : TestCase {
        private lateinit var console: ScadaElement
        private lateinit var relay: OvercurrentRelayElement
        private lateinit var supply: VoltageSource
        override fun id() = "aps_console_control_preserves_relay_interlocks"
        override fun width() = 24
        override fun depth() = 24
        override fun height() = 12
        override fun floorDepth() = 24
        override fun build(c: TestContext) {
            console = c.placeTransparent(Ids.transparent("Grid Control Console"), c.at(5, 1, 5)) as ScadaElement
            relay = c.placeSix(5120, c.at(7, 1, 5)) as OvercurrentRelayElement
            supply = VoltageSource("console supply", console.unit.input, null).setU(120.0)
            Eln.simulator.addElectricalComponent(supply)
        }
        override fun measure(c: TestContext) {
            try {
                val at = relay.coordonate.pos().asLong()
                c.check("wrong slot and a remote out-of-range address are refused", ScadaLink.telemetry(console, at, -1) == null &&
                    !ScadaLink.command(console, c.at(400, 1, 5).asLong(), relay.slot, true), "")
                val pos = relay.coordonate.pos()
                c.check("the console accepts a valid native binding",
                    console.unit.bind(doubleArrayOf(pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(), relay.slot + 1.0)), "")
                val bystander = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "bystander"))
                val control = ByteArrayOutputStream().also { bytes ->
                    DataOutputStream(bytes).use { it.writeByte(85); it.writeBoolean(true) }
                }
                console.networkUnserialize(DataInputStream(ByteArrayInputStream(control.toByteArray())), bystander)
                c.check("a nearby player's packet without the console menu does not operate the relay", !relay.contact.closed, "")
                c.check("typed snapshot and authorized native console resolve the mounted relay", ScadaLink.telemetry(console, at, relay.slot)?.state == "open" &&
                    ScadaLink.command(console, at, relay.slot, true) && relay.contact.closed, "")
                repeat(2) { relay.logic.step(.05, 500.0, false) }
                c.check("remote open and close preserve the latched trip", ScadaLink.command(console, at, relay.slot, false) &&
                    !ScadaLink.command(console, at, relay.slot, true) && !relay.contact.closed, "")
            } finally { Eln.simulator.removeElectricalComponent(supply); supply.breakConnection() }
        }
    }
}
