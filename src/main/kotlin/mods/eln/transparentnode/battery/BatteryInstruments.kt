package mods.eln.transparentnode.battery

import mods.eln.Eln
import mods.eln.client.power.PowerPanelDisplay
import mods.eln.gl.GL11
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Direction
import mods.eln.misc.LRDU
import mods.eln.misc.Utils
import mods.eln.misc.VoltageLevelColor
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeDescriptor
import mods.eln.node.six.SixNodeElement
import mods.eln.node.six.SixNodeElementRender
import mods.eln.node.six.SixNodeEntity
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.ThermalLoad
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalGateOutput
import mods.eln.sim.nbt.NbtElectricalGateOutputProcess
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sixnode.protection.BatteryManagementLogic
import mods.eln.transparentnode.standby.TransferContact
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

open class BatteryInstrumentDescriptor(name: String, val management: Boolean) :
    SixNodeDescriptor(name, BatteryInstrumentElement::class.java, BatteryInstrumentRender::class.java) {
    private val model = requireNotNull(Eln.obj.getObj(if (management) "bms" else "batteryshunt"))

    init {
        voltageLevelColor = VoltageLevelColor.Neutral
    }

    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player) else LRDU.Down
    override fun modelTurn(side: Direction, front: LRDU) = front
    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(BatteryReadout())

    fun draw(sample: BatteryReadout) {
        model.getPart("case")?.draw()
        if (!management) return
        GL11.glPushAttrib(0xFFFFF)
        try {
            GL11.glDisable(GL11.GL_TEXTURE_2D)
            PowerPanelDisplay.lamp(model, "ledok", sample.enabled && !sample.alarm, .12f, .9f, .25f)
            PowerPanelDisplay.lamp(model, "ledlow", sample.state == "LOW" || sample.state == "HIGH", .9f, .64f, .08f)
            PowerPanelDisplay.lamp(model, "ledfault", sample.alarm, 1f, .12f, .06f)
            repeat(5) { i ->
                PowerPanelDisplay.lamp(model, "seg$i", sample.batteries > 0 && sample.charge > i / 5.0, .08f, .8f, .43f)
            }
        } finally {
            GL11.glPopAttrib()
        }
    }

    override fun addInformation(stack: ItemStack, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        super.addInformation(stack, player, lines, advanced)
        if (management) lines.add(tr("Series protection on the positive conductor. Set nominal voltage and current limit."))
        else lines.add(tr("Measures the bank on its front. Left terminal sends a state-of-charge signal."))
        lines.add(tr("Front: battery side. Back: loads and chargers."))
    }
}

class BatteryManagementDescriptor(name: String) : BatteryInstrumentDescriptor(name, true)
class BatteryShuntDescriptor(name: String) : BatteryInstrumentDescriptor(name, false)

/** Uses the donor BMS hysteresis and shunt aggregation, and the native physical transfer contact. */
class BatteryInstrumentElement(node: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(node, side, descriptor), TelemetryDevice {
    private val desc = descriptor as BatteryInstrumentDescriptor
    val batteryLoad = NbtElectricalLoad("batteryLoad")
    val loadLoad = NbtElectricalLoad("loadLoad")
    private val series = if (desc.management) TransferContact(batteryLoad, loadLoad)
        else Resistor(batteryLoad, loadLoad).apply { r = 0.001 }
    private val contact = series as? TransferContact
    private val socOut = if (!desc.management) NbtElectricalGateOutput("socOut") else null
    private val soc = socOut?.let { NbtElectricalGateOutputProcess("socProcess", it) }
    val logic = BatteryManagementLogic().apply { nominalVoltage = 48.0; defaultCurrentLimit = 20.0 }
    private var scanTimer = 1.0
    private var measured = BatteryReadout()

    init {
        batteryLoad.rs = .000001
        loadLoad.rs = .000001
        electricalLoadList.addAll(listOf(batteryLoad, loadLoad))
        electricalComponentList.addAll(listOf(Resistor(batteryLoad, null).setR(1e10), Resistor(loadLoad, null).setR(1e10)))
        electricalComponentList.add(series)
        if (socOut != null && soc != null) {
            electricalLoadList.add(socOut)
            electricalComponentList.add(soc)
        }
        slowProcessList.add(IProcess(::tick))
        slowProcessList.add(NodePeriodicPublishProcess(node, .5, 0.0))
    }

    override fun initialize() {
        contact?.closed = logic.closed
    }

    private fun tick(dt: Double) {
        scanTimer += dt
        if (scanTimer >= .25) {
            scanTimer = 0.0
            measured = aggregate(BatteryTerminal.connected(batteryLoad, loadLoad, series))
            soc?.setOutputNormalized(measured.charge)
        }
        if (contact != null) {
            logic.step(dt, batteryLoad.u, loadLoad.u, contact.current)
            val overTemperature = measured.state == "OVER_TEMPERATURE" || measured.state == "VENTED"
            contact.closed = logic.closed && !overTemperature
        }
    }

    private fun aggregate(batteries: List<BatteryReadout>): BatteryReadout {
        if (batteries.isEmpty()) return BatteryReadout()
        val capacity = batteries.sumOf { it.coulombs }
        val storedCharge = batteries.sumOf { it.coulombs * it.charge }
        val chargePower = batteries.sumOf { it.chargePower }
        val dischargePower = batteries.sumOf { it.dischargePower }
        val net = dischargePower - chargePower
        val work = batteries.sumOf { it.cellPower }
        val usable = batteries.sumOf { it.usableEnergy }
        val fault = (batteries.firstOrNull { it.state == "OVER_TEMPERATURE" || it.state == "VENTED" }
            ?: batteries.firstOrNull { it.alarm })?.state
        val bankVoltage = batteries.maxOf { abs(it.volts) }
        return BatteryReadout(batteries.size, if (capacity > 0) (storedCharge / capacity).coerceIn(0.0, 1.0) else 0.0,
            batteries.sumOf { it.energy }, batteries.sumOf { it.capacity }, net,
            batteries.maxOf { it.celsius }, batteries.minOf { it.life }, bankVoltage, 0.0,
            fault ?: when {
                net > 1 -> "DISCHARGING"
                net < -1 -> "CHARGING"
                else -> "IDLE"
            },
            fault != null, true, if (net > 1 && work > 1) usable / work else 0.0,
            chargePower = chargePower, dischargePower = dischargePower)
    }

    fun readings(): BatteryReadout = if (contact == null) {
        measured.copy(volts = if (measured.batteries > 0) measured.volts else batteryLoad.u, amps = abs(series.current))
    } else {
        val managementFault = logic.state == BatteryManagementLogic.State.FAULT
        val state = if (measured.alarm) measured.state else logic.state.name
        measured.copy(volts = batteryLoad.u, amps = contact.current, state = state,
            alarm = measured.alarm || managementFault, enabled = contact.closed)
    }

    override fun getElectricalLoad(lrdu: LRDU): ElectricalLoad? = when (lrdu) {
        front -> batteryLoad
        front.inverse() -> loadLoad
        front.left() -> socOut
        else -> null
    }
    override fun getThermalLoad(lrdu: LRDU): ThermalLoad? = null
    override fun getConnectionMask(lrdu: LRDU) = when (lrdu) {
        front, front.inverse() -> NodeBase.maskElectricalPower
        front.left() -> if (socOut != null) NodeBase.maskElectricalOutputGate else 0
        else -> 0
    }

    override fun hasGui() = true
    override fun telemetry(): DeviceTelemetry = readings().telemetry(label.ifEmpty { desc.name })
    override fun getWaila(): Map<String, String> = readings().lines()
    override fun multiMeterString() = Utils.plotAmpere("Current: ", readings().amps)
    override fun thermoMeterString(): String =
        if (measured.batteries > 0) Utils.plotValue(measured.celsius, " °C") else ""

    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        readings().write(stream)
        stream.writeShort(logic.nominalVoltage.toInt())
        stream.writeShort(logic.effectiveCurrentLimit.toInt())
    }

    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer) {
        if (!desc.management || !DeviceControl.authorizedMenu(player, coordonate.pos(), ElnNodeMenu.SIX, slot)) return
        when (stream.readUnsignedByte()) {
            80 -> logic.nominalVoltage = next(logic.nominalVoltage, VOLTAGES)
            81 -> logic.currentLimit = next(logic.effectiveCurrentLimit, LIMITS)
        }
        needPublish()
    }

    private fun next(value: Double, allowed: DoubleArray) = allowed.firstOrNull { it > value } ?: allowed.first()

    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        if (desc.management) logic.readFromNBT(nbt)
    }

    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        if (desc.management) logic.writeToNBT(nbt)
    }

    companion object {
        private val VOLTAGES = doubleArrayOf(48.0, 120.0, 240.0, 400.0, 480.0, 800.0)
        private val LIMITS = doubleArrayOf(10.0, 20.0, 40.0, 80.0)
    }
}

class BatteryInstrumentRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor), BatteryReadoutView {
    private val desc = descriptor as BatteryInstrumentDescriptor
    val management get() = desc.management
    override var sample = BatteryReadout()
        private set
    var nominal = 48
        private set
    var limit = 20
        private set

    override fun publishUnserialize(stream: DataInputStream) {
        super.publishUnserialize(stream)
        sample = BatteryReadout.read(stream)
        nominal = stream.readUnsignedShort()
        limit = stream.readUnsignedShort()
    }

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        desc.draw(sample)
    }
}
