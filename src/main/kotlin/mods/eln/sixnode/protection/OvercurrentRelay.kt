package mods.eln.sixnode.protection

import mods.eln.api.Meters
import mods.eln.cable.CableRenderDescriptor
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Obj3D
import mods.eln.misc.RcInterpolator
import mods.eln.misc.UtilsClient
import mods.eln.misc.VoltageLevelColor
import mods.eln.network.ClientValues
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeDescriptor
import mods.eln.node.six.SixNodeElement
import mods.eln.node.six.SixNodeElementRender
import mods.eln.node.six.SixNodeEntity
import mods.eln.registry.ElnDeviceRegistry
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalGateInput
import mods.eln.sim.nbt.NbtElectricalGateOutput
import mods.eln.sim.nbt.NbtElectricalGateOutputProcess
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sound.SoundCommand
import mods.eln.transparentnode.standby.TransferContact
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

/** Donor relay body, contacts display and four terminals on the native six-node and voxel mounting. */
class OvercurrentRelayDescriptor(name: String, model: Obj3D) :
    SixNodeDescriptor(name, OvercurrentRelayElement::class.java, OvercurrentRelayRender::class.java) {
    private val body = model.getPart("case")
    private val lever = model.getPart("lever")
    private val flag = model.getPart("flag")
    private val ready = model.getPart("ledready")
    private val reclose = model.getPart("ledreclose")
    private val trip = model.getPart("ledtrip")
    val leverSpeed = lever?.getFloat("speed") ?: 0.08f
    private val openAngle = lever?.getFloat("alphaOff") ?: -30f
    private val closedAngle = lever?.getFloat("alphaOn") ?: 30f

    init {
        voltageLevelColor = VoltageLevelColor.Neutral
    }

    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(0f, OvercurrentRelayLogic.State.OPEN)
    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player).inverse() else LRDU.Left

    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        super.addInformation(stack, player, lines, advanced)
        lines.add(tr("Inverse-time breaker with optional automatic reclosing."))
        lines.add(tr("Front: feed. Back: load. Left: status output. Right: trip input."))
    }

    fun draw(amount: Float, state: OvercurrentRelayLogic.State) {
        body?.draw()
        lever?.draw(openAngle + amount * (closedAngle - openAngle), 0f, 0f, 1f)
        if (state == OvercurrentRelayLogic.State.LOCKED_OUT || state == OvercurrentRelayLogic.State.RECLOSING) flag?.draw()
        if (state == OvercurrentRelayLogic.State.CLOSED) UtilsClient.drawLight(ready) else ready?.draw()
        if (state == OvercurrentRelayLogic.State.RECLOSING && System.currentTimeMillis() / 400 % 2 == 0L)
            UtilsClient.drawLight(reclose) else reclose?.draw()
        if (state == OvercurrentRelayLogic.State.LOCKED_OUT) UtilsClient.drawLight(trip) else trip?.draw()
    }

    companion object {
        const val ID = 5120
    }
}

class OvercurrentRelayElement(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(node, side, descriptor), Lockable, TelemetryDevice, RemoteSwitch {
    val supply = NbtElectricalLoad("aLoad").apply { rs = .001 }
    val output = NbtElectricalLoad("bLoad").apply { rs = .001 }
    val contact = TransferContact(supply, output)
    val statusOut = NbtElectricalGateOutput("statusOut")
    private val statusProcess = NbtElectricalGateOutputProcess("statusProcess", statusOut)
    val remoteIn = NbtElectricalGateInput("remoteIn")
    val logic = OvercurrentRelayLogic().apply { defaultPickup = MAX_PICKUP }
    override val lockout = Lockout()
    private var shownState = logic.state
    private val remoteTrip get() = remoteIn.isConnected && remoteIn.stateHigh()
    private val overvoltage get() = abs(supply.u) > MAX_VOLTAGE || abs(output.u) > MAX_VOLTAGE

    init {
        electricalLoadList.addAll(listOf(supply, output, statusOut, remoteIn))
        electricalComponentList.addAll(listOf(contact, Resistor(supply, null).pullDown(),
            Resistor(output, null).pullDown(), statusProcess))
        electricalProcessList.add(IProcess { seconds ->
            logic.step(seconds, contact.current, remoteTrip || lockout.isLocked || overvoltage)
            applyState()
        })
        slowProcessList.add(NodePeriodicPublishProcess(node, .5, 0.0))
    }

    override fun initialize() = applyState(false)
    override fun hasGui() = true
    override fun getThermalLoad(lrdu: LRDU) = null
    override fun thermoMeterString() = ""
    override fun multiMeterString() = tr("Supply %1$, load %2$, current %3$", Meters.volts(supply.u), Meters.volts(output.u), Meters.amps(contact.current))
    override fun getWaila() = linkedMapOf(tr("State") to relayStateName(logic.state), tr("Current") to Meters.amps(contact.current),
        tr("Pickup") to Meters.amps(logic.effectivePickup), tr("Curve") to logic.curve.displayName()).also {
        if (lockout.isLocked) it[tr("Lockout")] = lockout.describe()
    }

    override fun getElectricalLoad(lrdu: LRDU): ElectricalLoad? = when (lrdu) {
        front -> supply
        front.inverse() -> output
        front.left() -> statusOut
        front.right() -> remoteIn
        else -> null
    }
    override fun getConnectionMask(lrdu: LRDU) = when (lrdu) {
        front, front.inverse() -> NodeBase.maskElectricalPower
        front.left() -> NodeBase.maskElectricalOutputGate
        front.right() -> NodeBase.maskElectricalInputGate
        else -> 0
    }

    override fun onBlockActivated(player: Player, side: Direction, x: Float, y: Float, z: Float): Boolean =
        Lockout.tryUse(this, coordonate, player) || super.onBlockActivated(player, side, x, y, z)

    override fun lockoutChanged() {
        if (lockout.isLocked && logic.state != OvercurrentRelayLogic.State.LOCKED_OUT) logic.open()
        applyState()
        needPublish()
    }

    fun operate(closed: Boolean, resetTrip: Boolean = false): Boolean {
        if (closed) {
            if (isBurnt || lockout.isLocked || remoteTrip || overvoltage) return false
            if (logic.closed) return true
            if (!resetTrip && logic.state != OvercurrentRelayLogic.State.OPEN) return false
            logic.close()
        } else if (logic.state != OvercurrentRelayLogic.State.LOCKED_OUT) logic.open()
        applyState()
        return true
    }

    override fun setRemoteClosed(closed: Boolean) = operate(closed)

    override fun telemetry() = DeviceTelemetry(label.ifEmpty { sixNodeElementDescriptor.name },
        mapOf("supply_v" to supply.u, "load_v" to output.u, "current_a" to contact.current,
            "pickup_a" to logic.effectivePickup, "trip_a" to logic.lastTripCurrent),
        if (lockout.isLocked) "padlocked" else logic.state.name.lowercase(java.util.Locale.ROOT),
        logic.state == OvercurrentRelayLogic.State.LOCKED_OUT)

    private fun applyState(audible: Boolean = true) {
        val closed = logic.closed && !lockout.isLocked && !isBurnt
        if (closed != contact.closed) {
            if (audible && !closed) mods.eln.sim.ContactArc.interrupt(coordonate, supply.u, contact.current, logic.effectivePickup)
            contact.closed = closed
            if (audible) play(SoundCommand(if (closed) "eln:circuit_breaker_close" else "eln:circuit_breaker_open").smallRange())
        }
        statusProcess.setOutputNormalized(when {
            closed -> 1.0
            logic.state == OvercurrentRelayLogic.State.RECLOSING -> .5
            else -> 0.0
        })
        if (shownState != logic.state) {
            shownState = logic.state
            needPublish()
        }
    }

    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer) {
        if (!DeviceControl.authorizedMenu(player, coordonate.pos(), ElnNodeMenu.SIX, slot)) return
        when (stream.readByte()) {
            SET_PICKUP -> logic.pickup = ClientValues.clamp(stream.readDouble(), 0.0, MAX_PICKUP, logic.pickup)
            SET_TMS -> logic.tms = ClientValues.clamp(stream.readDouble(), .01, 10.0, logic.tms)
            SET_INSTANT -> {
                val value = ClientValues.clamp(stream.readDouble(), 0.0, 50.0, logic.instantaneous)
                logic.instantaneous = if (value < 1.5) 0.0 else value
            }
            SET_DELAY -> logic.recloseDelay = ClientValues.clamp(stream.readDouble(), .2, 120.0, logic.recloseDelay)
            NEXT_CURVE -> logic.curve = TripCurve.entries[(logic.curve.ordinal + 1) % TripCurve.entries.size]
            NEXT_SHOTS -> logic.recloseShots = (logic.recloseShots + 1) % (OvercurrentRelayLogic.MAX_SHOTS + 1)
            OPERATE -> operate(!logic.closed, true)
            else -> return
        }
        needPublish()
    }

    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        RelayDisplay().apply {
            state = logic.state; pickup = logic.pickup; tms = logic.tms; curve = logic.curve
            instantaneous = logic.instantaneous; delay = logic.recloseDelay; shots = logic.recloseShots
            current = contact.current; lastTrip = logic.lastTripCurrent; locked = lockout.isLocked
        }.write(stream)
    }

    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        logic.readFromNBT(nbt)
        lockout.readFromNBT(nbt)
        if (lockout.isLocked && logic.state != OvercurrentRelayLogic.State.LOCKED_OUT) logic.open()
        applyState(false)
    }
    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        logic.writeToNBT(nbt)
        lockout.writeToNBT(nbt)
    }

    companion object {
        const val MAX_PICKUP = 40.0
        const val MAX_VOLTAGE = 480.0
        const val SET_PICKUP: Byte = 1
        const val SET_TMS: Byte = 2
        const val SET_INSTANT: Byte = 3
        const val SET_DELAY: Byte = 4
        const val NEXT_CURVE: Byte = 5
        const val NEXT_SHOTS: Byte = 6
        const val OPERATE: Byte = 7
    }
}

fun relayStateName(state: OvercurrentRelayLogic.State) = when (state) {
    OvercurrentRelayLogic.State.CLOSED -> tr("Closed")
    OvercurrentRelayLogic.State.OPEN -> tr("Open")
    OvercurrentRelayLogic.State.RECLOSING -> tr("Waiting to reclose")
    OvercurrentRelayLogic.State.LOCKED_OUT -> tr("Locked out")
}

class RelayDisplay {
    var state = OvercurrentRelayLogic.State.OPEN
    var pickup = 0.0
    var tms = .1
    var curve = TripCurve.STANDARD_INVERSE
    var instantaneous = 8.0
    var delay = 5.0
    var shots = 0
    var current = 0.0
    var lastTrip = 0.0
    var locked = false

    fun write(out: DataOutputStream) {
        out.writeByte(state.ordinal); out.writeDouble(pickup); out.writeDouble(tms); out.writeByte(curve.ordinal)
        out.writeDouble(instantaneous); out.writeDouble(delay); out.writeByte(shots)
        out.writeDouble(current); out.writeDouble(lastTrip); out.writeBoolean(locked)
    }
    fun read(input: DataInputStream) {
        state = OvercurrentRelayLogic.State.entries[input.readUnsignedByte()]
        pickup = input.readDouble(); tms = input.readDouble(); curve = TripCurve.entries[input.readUnsignedByte()]
        instantaneous = input.readDouble(); delay = input.readDouble(); shots = input.readUnsignedByte()
        current = input.readDouble(); lastTrip = input.readDouble(); locked = input.readBoolean()
    }
}

class OvercurrentRelayRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor) {
    private val model = descriptor as OvercurrentRelayDescriptor
    private val lever = RcInterpolator(model.leverSpeed)
    val display = RelayDisplay()

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        model.draw(lever.get(), display.state)
    }
    override fun refresh(deltaT: Float) {
        super.refresh(deltaT)
        lever.target = if (display.state == OvercurrentRelayLogic.State.CLOSED) 1f else 0f
        lever.step(deltaT)
    }
    override fun publishUnserialize(stream: DataInputStream) {
        super.publishUnserialize(stream)
        display.read(stream)
    }
    override fun getCableRender(lrdu: LRDU): CableRenderDescriptor = when (lrdu) {
        front, front.inverse() -> ElnDeviceRegistry.highVoltageCableDescriptor.render
        else -> ElnDeviceRegistry.signalCableDescriptor.render
    }
}
