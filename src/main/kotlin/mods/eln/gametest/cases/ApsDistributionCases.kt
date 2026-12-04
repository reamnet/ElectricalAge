package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.node.NodeMenus
import mods.eln.node.voxel.CablePlacer
import mods.eln.item.Lockout
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.sixnode.electricalcable.UtilityCables
import mods.eln.transparentnode.industrial.ScadaLink
import mods.eln.utility.distribution.BreakerBoxLogic
import mods.eln.utility.distribution.IndustrialBoardDescriptor
import mods.eln.utility.distribution.IndustrialBoardElement
import mods.eln.utility.distribution.IndustrialBoardProfile
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import java.util.UUID
import kotlin.math.abs

class ApsDistributionCases : TestCase {
    override fun id() = "aps05_board_independent_ways_and_worker_controls"
    override fun ticks() = 34
    private lateinit var board: IndustrialBoardElement

    override fun build(c: TestContext) {
        board = c.placeTransparent(IndustrialBoardDescriptor.FIRST_ID + IndustrialBoardProfile.MAIN_DISTRIBUTION.ordinal,
            c.at(3, 1, 1)) as IndustrialBoardElement
        val feeder = SwitchableVoltageSource("board supply").apply {
            connectTo(board.feeder, null)
            u = 400.0
            enabled = true
        }
        val normal = Resistor(board.ways[0], null).setR(40.0)
        val fault = Resistor(board.ways[1], null).setR(40.0)
        val parts = listOf(feeder, normal, fault)
        parts.forEach(Eln.simulator::addElectricalComponent)
        c.after(5) {
            c.check("funded branches carry measured current", board.amps(1) in 9.5..10.5 && board.amps(2) in 9.5..10.5,
                board.telemetry().toString())
            fault.r = 2.5
        }
        c.after(17) {
            c.check("faulted way trips before incomer; adjacent load remains supplied",
                board.state(2) == BreakerBoxLogic.State.TRIPPED && board.amps(1) in 9.5..10.5 && board.volts(2) < 1.0 && board.closed(0),
                board.telemetry().toString())
            c.check("remote switch cannot reset a branch trip", !ScadaLink.commandDevice(board, 2, true), "")
            fault.r = 40.0
        }
        c.after(26) {
            try { verifyControls(c) } finally {
                for (part in parts.asReversed()) {
                    Eln.simulator.removeElectricalComponent(part)
                    part.breakConnection()
                }
            }
        }
    }

    private fun verifyControls(c: TestContext) {
        val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "board-worker"))
        player.setGameMode(GameType.SURVIVAL)
        val pos = board.coordonate().pos()
        player.snapTo(pos.x + .5, pos.y.toDouble(), pos.z + 1.5, 0f, 0f)
        fun click(action: Int, circuit: Int, data: Int = 0) = board.networkUnserialize(c.stream {
            it.writeByte(action); it.writeByte(circuit)
            if (action == 85 || action == 86) it.writeByte(data)
            if (action == 84) it.writeUTF("Mill feeder")
        }, player)
        click(80, 2)
        c.check("packet without this board's menu cannot reset the trip", !board.closed(2), "")
        player.containerMenu = requireNotNull(NodeMenus.menu(19, player, board.node, -1))
        click(80, 2)
        click(84, 2)
        click(86, 2, 8)
        click(85, 2, 9)
        c.check("local reset, label and SCADA contact share the native state",
            board.closed(2) && ScadaDevices.contacts(board)[2].label == "Mill feeder", "")
        // Initialize within the present hour, then cross the next two Minecraft clock boundaries.
        board.schedule(1000)
        board.schedule(2000)
        c.check("schedule opens one way while the other stays closed", !board.closed(2) && board.closed(1), "")
        board.schedule(3000)
        c.check("schedule restores the addressed healthy way", board.closed(2), "")
        player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("Lockout Padlock", 1))
        Lockout.tryUse(board, board.coordonate(), player)
        c.check("padlock opens the incomer and ways; remote close is denied",
            board.circuits.none(board::closed) && !ScadaLink.commandDevice(board, 0, true) && !ScadaLink.commandDevice(board, 1, true), "")
        val saved = CompoundTag().also(board::writeToNBT)
        val copy = IndustrialBoardElement(board.node, board.descriptor).also { it.readFromNBT(saved) }
        c.check("NBT retains padlock, labels, ratings and schedules", copy.lockout.isLocked && !copy.closed(0) &&
            copy.circuitName(2) == "Mill feeder" && copy.rating(2) == board.rating(2) &&
            saved.getIntOr("onHour1", -1) == 9 && saved.getIntOr("offHour1", -1) == 8, "")
        Lockout.tryUse(board, board.coordonate(), player)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
        c.check("releasing the padlock leaves the incomer isolated until an intentional close",
            !board.closed(0) && ScadaLink.commandDevice(board, 0, true), "")
        player.containerMenu = player.inventoryMenu
    }

    override fun measure(c: TestContext) {
        c.check("managed floor cabinet reserves the native upper block",
            board.descriptor.getGhostGroup(board.front).size() == 1 && abs(board.nominalVoltage - 400) == 0, "")
        val ghost = board.coordonate().pos().above()
        val side = board.front.right().toEnumFacing()
        val end = ghost.below().relative(side, 3)
        for (distance in 1..3) c.floor(ghost.below().relative(side, distance))
        val worker = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "board-cable-worker"))
        worker.setGameMode(GameType.SURVIVAL)
        val wire = UtilityCables.all.first { it.sizeLabel == "8/3" && it.insulated }
        val spool = wire.newItemStack().also { wire.setRemainingLengthMeters(it, 8.0) }
        worker.setItemInHand(InteractionHand.MAIN_HAND, spool)
        try {
            val port = Vec3.atBottomCenterOf(ghost).add(side.stepX * .5, .125, side.stepZ * .5)
            val floor = Vec3.atBottomCenterOf(end.above())
            val feet = Vec3.atBottomCenterOf(ghost.relative(side, 2))
            worker.snapTo(feet.x, feet.y, feet.z, 0f, 0f)
            c.rightClick(worker, ghost, side, port)
            c.rightClick(worker, end, Direction.UP, floor)
            c.rightClick(worker, end, Direction.UP, floor)
            c.check("the upper cabinet terminal accepts a real AWG click without opening the menu",
                worker.containerMenu === worker.inventoryMenu && c.voxelAt(ghost.relative(side)) != null &&
                    c.nodeAt(ghost).nodeConnectionList.size == 1 &&
                    wire.getRemainingLengthMeters(spool) == 5.5, "${wire.getRemainingLengthMeters(spool)} m remaining")
        } finally {
            CablePlacer.cancelForTests(worker.uuid)
        }
    }
}

class ApsBuswayCase : TestCase {
    override fun id() = "aps05_enclosed_busway_board_and_paid_feeder"
    override fun width() = 24
    override fun height() = 12
    override fun depth() = 24
    override fun floorDepth() = depth()
    override fun ticks() = 25
    private lateinit var board: IndustrialBoardElement
    private lateinit var busway: mods.eln.utility.modular.BusbarElement
    private lateinit var source: SwitchableVoltageSource
    private lateinit var load: Resistor

    override fun build(c: TestContext) {
        val at = c.at(7, 1, 7)
        board = c.placeTransparent(IndustrialBoardDescriptor.FIRST_ID + IndustrialBoardProfile.SUB_MAIN_CABINET.ordinal, at) as IndustrialBoardElement
        val left = board.front.left().toEnumFacing()
        val right = left.opposite
        val input = c.placeTransparent(mods.eln.utility.modular.Busbars.ENCLOSED_ID, at.relative(left)) as mods.eln.utility.modular.BusbarElement
        val corner = c.placeTransparent(mods.eln.utility.modular.Busbars.ENCLOSED_ID, at.relative(left, 2)) as mods.eln.utility.modular.BusbarElement
        val end = c.placeTransparent(mods.eln.utility.modular.Busbars.ENCLOSED_ID,
            at.relative(left, 2).relative(board.front.toEnumFacing())) as mods.eln.utility.modular.BusbarElement
        busway = c.placeTransparent(mods.eln.utility.modular.Busbars.ENCLOSED_ID, at.relative(right)) as mods.eln.utility.modular.BusbarElement
        val wire = mods.eln.sixnode.electricalcable.UtilityCables.all.first {
            it.sizeLabel == "8 AWG" && it.insulationVoltageRating == 600.0 && it.insulated
        }
        val spool = wire.newItemStack().also { wire.setRemainingLengthMeters(it, 8.0) }
        val cable = at.relative(right, 2)
        val points = if (right.axis == net.minecraft.core.Direction.Axis.X) intArrayOf(0, 8, 16, 8)
            else intArrayOf(8, 0, 8, 16)
        val error = mods.eln.node.voxel.AwgCablePart.place(c.level(), cable, points[0], points[1], points[2], points[3], spool)
        c.check("native feeder debits one paid metre", error == null && wire.getRemainingLengthMeters(spool) == 7.0, "$error")
        val cableNode = requireNotNull(c.voxelAt(cable))
        var outer: mods.eln.sim.ElectricalLoad? = null
        cableNode.liveLinksForDiff { link ->
            if (link[3] == "AWG run") outer = link[if (right.stepX + right.stepZ > 0) 2 else 1] as mods.eln.sim.ElectricalLoad
        }
        source = SwitchableVoltageSource("busway supply").apply {
            connectTo(end.load, null)
            u = 400.0
            enabled = true
        }
        load = Resistor(requireNotNull(outer), null).setR(40.0)
        Eln.simulator.addElectricalComponent(source)
        Eln.simulator.addElectricalComponent(load)
        c.after(8) {
            c.check("corner and straight enclosed busway resolve to native rigid joints",
                Integer.bitCount(corner.arms) == 2 && Integer.bitCount(input.arms) == 2 && input.load.u > 390.0,
                "corner=${corner.arms} input=${input.arms}, ${input.load.u} V")
            c.check("board supplies adjacent enclosed busway and the paid AWG feeder", load.current in 9.4..10.1 && board.amps(1) > 9.4,
                "load=${load.current} board=${board.amps(1)}")
            c.check("SCADA and the thermal instrument read the rigid bar simulation",
                ScadaDevices.supported(busway) && busway.telemetry().readings["temperature_c"] == busway.heat.absoluteCelsius, "")
            ScadaLink.commandDevice(board, 1, false)
        }
    }

    override fun measure(c: TestContext) {
        try {
            c.check("open board way isolates its downstream duct and paid AWG", abs(load.current) < .001 && board.closed(0), "${load.current} A")
        } finally {
            for (part in listOf(load, source)) {
                Eln.simulator.removeElectricalComponent(part)
                part.breakConnection()
            }
        }
    }
}

class ApsTransformerTapCase : TestCase {
    override fun id() = "aps05_modular_transformer_automatic_tap"
    override fun width() = 32
    override fun depth() = 16
    override fun height() = 28
    override fun floorDepth() = depth()
    override fun ticks() = 130
    private lateinit var transformer: mods.eln.utility.modular.ModularTransformerElement
    private lateinit var source: SwitchableVoltageSource
    private lateinit var load: Resistor

    override fun build(c: TestContext) {
        transformer = c.placeTransparent(mods.eln.utility.modular.ModularTransformerKind.DISTRIBUTION.id, c.at(10, 1, 8))
            as mods.eln.utility.modular.ModularTransformerElement
        check(transformer.configure(400, 230, 1, 0, 100, 110))
        transformer.setAutoTap(true)
        source = SwitchableVoltageSource("tap primary").apply {
            connectTo(transformer.inputs[0], null)
            u = 380.0
            enabled = true
        }
        load = Resistor(transformer.outputs[0], null).setR(40.0)
        Eln.simulator.addElectricalComponent(source)
        Eln.simulator.addElectricalComponent(load)
        c.after(55) {
            c.check("tap controller waits through transient undervoltage", transformer.tap == 0, "tap=${transformer.tap}")
        }
    }
    override fun measure(c: TestContext) {
        try {
            c.check("automatic step raises the native secondary within the existing tap range",
                transformer.tap == 1 && transformer.outputs[0].u in 219.0..223.0 && transformer.autoTap,
                transformer.telemetry().toString())
            val saved = CompoundTag().also(transformer::writeToNBT)
            c.check("tap and automatic setting are persisted", saved.getBooleanOr("yardAutoTap", false) &&
                saved.getIntOr("yardTap", 0) == 1, "")
            c.check("the shared switch can isolate and restore a healthy transformer",
                ScadaLink.commandDevice(transformer, 0, false) && !transformer.energized &&
                    ScadaLink.commandDevice(transformer, 0, true) && transformer.energized, "")
        } finally {
            for (part in listOf(load, source)) {
                Eln.simulator.removeElectricalComponent(part)
                part.breakConnection()
            }
        }
    }
}

class ApsHazardProfileCase : TestCase {
    override fun id() = "aps05_hazard_profile"
    override fun build(c: TestContext) = Unit
    override fun measure(c: TestContext) {
        val expected = System.getProperty("eln.aps.testHazards", "off") == "on"
        c.check("packaged server reads all three explicit hazard settings",
            mods.eln.ElnConfig.contactArcEffects() == expected && mods.eln.ElnConfig.contactArcDamage() == expected &&
                mods.eln.ElnConfig.batteryVentEffects() == expected, "expected=$expected")
    }
}
