// Board protection and model behavior adapted from donor sixnode/breakerbox/{BreakerBox,SubMainBoard,MainBoard}.kt.
// Donor aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.utility.distribution

import mods.eln.Eln
import mods.eln.gl.GL11
import mods.eln.ghost.GhostGroup
import mods.eln.i18n.I18N
import mods.eln.i18n.I18N.tr
import mods.eln.gui.ElnNodeMenu
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Utils
import mods.eln.misc.UtilsClient
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.TelemetryDevice
import mods.eln.node.transparent.PowerCabinetDescriptor
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeDescriptor
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.node.transparent.TransparentNodeElementRender
import mods.eln.node.transparent.TransparentNodeEntity
import mods.eln.sim.ContactArc
import mods.eln.sim.IProcess
import mods.eln.sim.ThermalLoad
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sound.SoundCommand
import mods.eln.transparentnode.standby.TransferContact
import mods.eln.utility.modular.BusbarElement
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

enum class IndustrialBoardProfile(
    val title: String, val model: String, val wall: Boolean, val ways: Int, val voltages: IntArray,
    val branchRatings: DoubleArray, val mainRatings: DoubleArray, val wayDelay: Double, val wayScale: Double
) {
    BREAKER_BOX("Industrial Breaker Box", "breakerbox50", true, 3, intArrayOf(48, 120, 230),
        BreakerBoxLogic.DEFAULT_RATINGS, doubleArrayOf(16.0, 20.0, 25.0, 32.0, 40.0), 0.0, 1.0),
    SUB_MAIN_BOARD("Industrial Sub-Main Board", "smdb", true, 3, intArrayOf(120, 230, 240, 400),
        doubleArrayOf(10.0, 16.0, 20.0, 25.0, 32.0, 40.0),
        doubleArrayOf(32.0, 40.0, 50.0, 63.0, 80.0), .1, 2.0),
    SUB_MAIN_CABINET("Industrial Sub-Main Cabinet", "smdbtall", false, 3, intArrayOf(230, 240, 400),
        doubleArrayOf(16.0, 25.0, 32.0, 40.0, 50.0, 63.0),
        doubleArrayOf(50.0, 63.0, 80.0, 100.0, 125.0), .1, 2.0),
    MAIN_DISTRIBUTION("Industrial Main Distribution Board", "mdb", false, 4, intArrayOf(230, 240, 400),
        doubleArrayOf(25.0, 40.0, 50.0, 63.0, 80.0, 100.0),
        doubleArrayOf(80.0, 100.0, 125.0, 160.0, 180.0), .3, 4.0);

    val defaultVoltage get() = when (this) {
        BREAKER_BOX -> 48
        SUB_MAIN_BOARD -> 230
        else -> 400
    }
}

class IndustrialBoardDescriptor(name: String, val profile: IndustrialBoardProfile) :
    PowerCabinetDescriptor(name, IndustrialBoardElement::class.java, IndustrialBoardRender::class.java, profile.wall) {
    private val model = requireNotNull(Eln.obj.getObj(profile.model))
    private val handles = Array(profile.ways) { model.getPart("handle$it") }
    private val lamps = Array(profile.ways) { model.getPart("led$it") }

    init {
        if (!profile.wall) ghostGroup = GhostGroup().apply { addElement(0, 1, 0) }
    }

    fun draw(front: Direction, states: IntArray, incoming: Int) {
        GL11.glPushMatrix()
        try {
            (if (profile.wall) front.inverse else front).glRotateXnRef()
            if (profile.wall) GL11.glTranslatef(-.24f, 0f, 0f)
            model.getPart("case")?.draw()
            for (i in handles.indices) {
                val angle = leverAngle(states[i])
                handles[i]?.draw(angle, 0f, if (profile.wall) 1f else 0f, if (profile.wall) 0f else -1f)
                if (states[i] == BreakerBoxLogic.State.TRIPPED.ordinal) UtilsClient.drawLight(lamps[i])
                else lamps[i]?.draw()
            }
            model.getPart("isolator")?.draw(leverAngle(incoming) * (40f / 35f), 0f,
                if (profile.wall) 1f else 0f, if (profile.wall) 0f else -1f)
        } finally { GL11.glPopMatrix() }
    }

    private fun leverAngle(state: Int) = when (state) {
        BreakerBoxLogic.State.ON.ordinal -> 35f
        BreakerBoxLogic.State.TRIPPED.ordinal -> 0f
        else -> -35f
    }
    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(Direction.ZP, IntArray(profile.ways), 0)
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        lines.add(tr("%1$ switched ways. %2$ V service", profile.ways, profile.voltages.joinToString("/")))
        lines.add(tr("Up to %1$ A per way and %2$ A at the incomer", profile.branchRatings.last().toInt(), profile.mainRatings.last().toInt()))
    }

    companion object {
        const val FIRST_ID = 4736
        @JvmStatic fun register() {
            for (profile in IndustrialBoardProfile.entries)
                Eln.transparentNodeItem.addDescriptor(FIRST_ID + profile.ordinal,
                    IndustrialBoardDescriptor(I18N.TR_NAME(I18N.Type.NONE, profile.title), profile))
        }
    }
}

class IndustrialBoardElement(node: TransparentNode, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElement(node, descriptor), TelemetryDevice, Lockable {
    private val cabinet = descriptor as IndustrialBoardDescriptor
    private val profile = cabinet.profile
    val feeder = NbtElectricalLoad("industrialFeeder").apply { rs = .000001 }
    private val bus = NbtElectricalLoad("industrialBus")
    val ways = List(profile.ways) { NbtElectricalLoad("industrialWay$it").apply { rs = .000001 } }
    private val incomerContact = TransferContact(feeder, bus)
    private val contacts = ways.map { TransferContact(bus, it) }
    private val incomer = BreakerBoxLogic(profile.mainRatings, profile.mainRatings.first(), 1,
        profile.wayDelay + .1, profile.wayScale + 1)
    private val breakers = BreakerBoxLogic(profile.branchRatings, 16.0, profile.ways, profile.wayDelay, profile.wayScale)
    private val names = Array(profile.ways) { "" }
    private val onHours = IntArray(profile.ways) { -1 }
    private val offHours = IntArray(profile.ways) { -1 }
    private var lastHour = -1
    var nominalVoltage = profile.defaultVoltage
        private set
    override val lockout = Lockout()
    private var cabinetTop: mods.eln.misc.GhostPowerNode? = null

    init {
        val loads = listOf(feeder, bus) + ways
        electricalLoadList.addAll(loads)
        electricalComponentList.add(incomerContact)
        electricalComponentList.addAll(contacts)
        electricalComponentList.addAll(loads.map { Resistor(it, null).pullDown() })
        electricalProcessList.add(IProcess(::step))
        slowProcessList.add(NodePeriodicPublishProcess(node, .5, .25))
        applyContacts()
    }

    private fun applyContacts() {
        incomerContact.closed = incomer.closed(0) && !lockout.isLocked && !isBurnt
        for (i in contacts.indices) contacts[i].closed = breakers.closed(i) && !lockout.isLocked && !isBurnt
    }

    private fun step(dt: Double) {
        val overVoltage = abs(feeder.u) > nominalVoltage * 1.3
        val incoming = if (overVoltage) incomer.ratedCurrent(0) * BreakerBoxLogic.MAGNETIC_TRIP else incomerContact.current
        val mainTrip = incomer.step(0, incoming, dt)
        if (mainTrip) interrupt(0)
        var tripped = mainTrip
        for (i in ways.indices) {
            if (!breakers.step(i, contacts[i].current, dt)) continue
            interrupt(i + 1)
            tripped = true
        }
        if (tripped) {
            applyContacts()
            play(SoundCommand("eln:circuit_breaker_open").smallRange())
            needPublish()
        }
        val world = node.coordonate.world() as? ServerLevel ?: return
        val pos = coordonate().pos()
        if (world.chunkSource.getChunkNow(pos.x shr 4, pos.z shr 4) != null) schedule(world.overworldClockTime)
        else lastHour = -1
    }

    internal fun schedule(time: Long) {
        val hour = mods.eln.utility.breakerScheduleHour(time)
        if (hour == lastHour) return
        val previous = lastHour
        lastHour = hour
        if (previous < 0) return
        for (i in ways.indices) {
            if (offHours[i] == hour) switch(i + 1, false)
            else if (onHours[i] == hour) switch(i + 1, true)
        }
    }

    internal fun circuitName(index: Int) = if (index == 0) tr("Incomer")
        else names[index - 1].ifBlank { tr("Way %1$", index) }
    internal fun state(index: Int) = if (index == 0) incomer.state[0] else breakers.state[index - 1]
    internal fun closed(index: Int) = if (index == 0) incomerContact.closed else contacts[index - 1].closed
    internal fun rating(index: Int) = if (index == 0) incomer.ratedCurrent(0) else breakers.ratedCurrent(index - 1)
    internal fun amps(index: Int) = abs(if (index == 0) incomerContact.current else contacts[index - 1].current)
    internal fun volts(index: Int) = abs(if (index == 0) feeder.u else ways[index - 1].u)
    internal val circuits get() = 0..ways.size
    private fun interrupt(index: Int) = ContactArc.interrupt(coordonate(), maxOf(abs(bus.u), volts(index)),
        amps(index), rating(index))

    internal fun switch(index: Int, on: Boolean, localReset: Boolean = false): Boolean {
        if (index !in circuits || on && (isBurnt || lockout.isLocked || abs(feeder.u) > nominalVoltage * 1.3)) return false
        val logic = if (index == 0) incomer else breakers
        val circuit = if (index == 0) 0 else index - 1
        if (logic.state[circuit] == BreakerBoxLogic.State.TRIPPED && on && !localReset) return false
        if (logic.closed(circuit) != on) {
            if (!on) interrupt(index)
            logic.toggle(circuit)
            applyContacts()
            play(SoundCommand(if (on) "eln:circuit_breaker_close" else "eln:circuit_breaker_open").smallRange())
            needPublish()
        }
        return true
    }

    override fun initialize() {
        cabinet.checkWallSupport(this)
        if (!profile.wall) {
            cabinetTop?.onBreakBlock()
            cabinetTop = mods.eln.misc.GhostPowerNode(coordonate(), front, mods.eln.misc.Coordonate(0, 1, 0, 0)) { side, edge ->
                ways.getOrNull(3)?.takeIf { side == front.right() && edge == LRDU.Down }
            }.also { it.initialize() }
        }
        connect()
    }
    override fun onBreakElement() {
        super.onBreakElement()
        cabinetTop?.onBreakBlock()
        cabinetTop = null
    }
    override fun onNeighborBlockChange() {
        super.onNeighborBlockChange()
        cabinet.checkWallSupport(this)
    }
    override fun getElectricalLoad(side: Direction, edge: LRDU): NbtElectricalLoad? {
        if (edge == LRDU.Down && ((node.getNeighbor(side) as? TransparentNode)?.element as? BusbarElement)?.bar?.enclosed == true)
            return rigidPort(side)
        return port(side).takeIf { cabinet.acceptsCable(front, side, edge) }
    }
    internal fun rigidPort(side: Direction) = port(side).takeIf { !side.isY }
    private fun port(side: Direction): NbtElectricalLoad? {
        return when (side) {
            front.left() -> feeder
            front.right() -> ways[0]
            (if (profile.wall) Direction.YP else front) -> ways[1]
            (if (profile.wall) Direction.YN else front.inverse) -> ways[2]
            else -> null
        }
    }
    override fun getConnectionMask(side: Direction, edge: LRDU) =
        if (getElectricalLoad(side, edge) != null) NodeBase.maskElectricalPower else 0
    override fun getThermalLoad(side: Direction, edge: LRDU): ThermalLoad? = null
    override fun thermoMeterString(side: Direction): String? = null
    override fun multiMeterString(side: Direction) = Utils.plotUIP(feeder.u, amps(0))
    override fun onBlockActivated(player: Player, side: Direction, x: Float, y: Float, z: Float) =
        Lockout.tryUse(this, coordonate(), player)
    override fun lockoutChanged() {
        if (lockout.isLocked && incomer.closed(0)) {
            interrupt(0)
            incomer.toggle(0)
        }
        applyContacts()
        needPublish()
    }
    override fun hasGui() = true

    internal fun circuitTelemetry(index: Int): DeviceTelemetry? {
        if (index !in circuits) return null
        return DeviceTelemetry(circuitName(index),
            mapOf("voltage_v" to volts(index), "current_a" to amps(index), "rating_a" to rating(index)),
            if (lockout.isLocked) "locked" else state(index).name.lowercase(), state(index) == BreakerBoxLogic.State.TRIPPED)
    }
    override fun telemetry(): DeviceTelemetry {
        val readings = linkedMapOf("voltage_v" to volts(0), "current_a" to amps(0), "nominal_v" to nominalVoltage.toDouble())
        for (i in 1..ways.size) {
            readings["way_${i}_a"] = amps(i)
            readings["way_${i}_v"] = volts(i)
        }
        val alarm = circuits.any { state(it) == BreakerBoxLogic.State.TRIPPED }
        return DeviceTelemetry(label.ifBlank { cabinet.name }, readings,
            if (lockout.isLocked) "locked" else if (alarm) "tripped" else if (closed(0)) "fed" else "isolated", alarm)
    }
    override fun getWaila() = linkedMapOf(tr("Status") to telemetry().state,
        tr("Feeder") to Utils.plotUIP(feeder.u, amps(0))).apply {
        for (i in 1..ways.size) put(circuitName(i), Utils.plotUIP(volts(i), amps(i)))
    }

    override fun readFromNBT(tag: CompoundTag) {
        super.readFromNBT(tag)
        incomer.readFromNBT(tag, "incomer_")
        breakers.readFromNBT(tag)
        lockout.readFromNBT(tag)
        nominalVoltage = tag.getIntOr("serviceVoltage", profile.defaultVoltage).takeIf { it in profile.voltages }
            ?: profile.defaultVoltage
        for (i in ways.indices) {
            names[i] = tag.getStringOr("wayName$i", "").take(24)
            onHours[i] = tag.getIntOr("onHour$i", -1).coerceIn(-1, 23)
            offHours[i] = tag.getIntOr("offHour$i", -1).coerceIn(-1, 23)
        }
        applyContacts()
    }
    override fun writeToNBT(tag: CompoundTag) {
        super.writeToNBT(tag)
        incomer.writeToNBT(tag, "incomer_")
        breakers.writeToNBT(tag)
        lockout.writeToNBT(tag)
        tag.putInt("serviceVoltage", nominalVoltage)
        for (i in ways.indices) {
            tag.putString("wayName$i", names[i])
            tag.putInt("onHour$i", onHours[i])
            tag.putInt("offHour$i", offHours[i])
        }
    }
    override fun networkSerialize(out: DataOutputStream) {
        super.networkSerialize(out)
        out.writeBoolean(lockout.isLocked)
        out.writeShort(nominalVoltage)
        for (i in circuits) {
            out.writeByte(state(i).ordinal)
            out.writeFloat(rating(i).toFloat())
            out.writeFloat(volts(i).toFloat())
            out.writeFloat(amps(i).toFloat())
            if (i > 0) {
                out.writeUTF(names[i - 1])
                out.writeByte(onHours[i - 1])
                out.writeByte(offHours[i - 1])
            }
        }
    }
    override fun networkUnserialize(input: DataInputStream, player: ServerPlayer): Byte {
        if (!DeviceControl.authorizedMenu(player, coordonate().pos(), ElnNodeMenu.TRANSPARENT)) return 0
        val action = super.networkUnserialize(input)
        if (action.toInt() !in 80..86 || lockout.isLocked) return action
        val i = input.readUnsignedByte()
        if (i !in circuits) return action
        when (action.toInt()) {
            80 -> switch(i, state(i) != BreakerBoxLogic.State.ON, localReset = true)
            81, 82 -> if (state(i) != BreakerBoxLogic.State.ON) {
                if (i == 0) incomer.cycleRating(0, action.toInt() == 81)
                else breakers.cycleRating(i - 1, action.toInt() == 81)
            }
            83 -> if (i == 0 && !closed(0) && abs(feeder.u) < 1.0)
                nominalVoltage = profile.voltages[(profile.voltages.indexOf(nominalVoltage) + 1) % profile.voltages.size]
            84 -> if (i > 0) names[i - 1] = input.readUTF().filterNot(Char::isISOControl).trim().take(24)
            85 -> if (i > 0) onHours[i - 1] = input.readByte().toInt().coerceIn(-1, 23)
            86 -> if (i > 0) offHours[i - 1] = input.readByte().toInt().coerceIn(-1, 23)
        }
        needPublish()
        return action
    }
}

class IndustrialBoardRender(entity: TransparentNodeEntity, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElementRender(entity, descriptor) {
    val cabinet = descriptor as IndustrialBoardDescriptor
    val states = IntArray(cabinet.profile.ways + 1)
    val ratings = FloatArray(states.size)
    val volts = FloatArray(states.size)
    val amps = FloatArray(states.size)
    val names = Array(states.size) { "" }
    val onHours = IntArray(states.size) { -1 }
    val offHours = IntArray(states.size) { -1 }
    var locked = false
        private set
    var voltage = cabinet.profile.defaultVoltage
        private set

    override fun networkUnserialize(input: DataInputStream) {
        super.networkUnserialize(input)
        locked = input.readBoolean()
        voltage = input.readUnsignedShort()
        for (i in states.indices) {
            states[i] = input.readUnsignedByte()
            ratings[i] = input.readFloat()
            volts[i] = input.readFloat()
            amps[i] = input.readFloat()
            if (i > 0) {
                names[i] = input.readUTF()
                onHours[i] = input.readByte().toInt()
                offHours[i] = input.readByte().toInt()
            }
        }
    }
    fun command(action: Int, index: Int, value: Int = 0, name: String = "") {
        val packet = ByteArrayOutputStream()
        DataOutputStream(packet).use { out ->
            preparePacketForServer(out)
            out.writeByte(action)
            out.writeByte(index)
            if (action == 84) out.writeUTF(name.take(24))
            if (action == 85 || action == 86) out.writeByte(value)
        }
        sendPacketToServer(packet)
    }
    override fun draw() = cabinet.draw(front, states.copyOfRange(1, states.size), states[0])
}
