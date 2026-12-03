package mods.eln.sixnode.panelmeter

import mods.eln.api.Meters
import mods.eln.cable.CableRenderDescriptor
import mods.eln.i18n.I18N.tr
import mods.eln.misc.*
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.*
import mods.eln.registry.ElnDeviceRegistry
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.ThermalLoad
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalLoad
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.math.abs

// Donor PanelMeter.kt, LGPL v3. Native 26.3 connection, item drawing and save adapters.
class PanelMeterDescriptor(name: String, obj: Obj3D, val ammeter: Boolean) :
    SixNodeDescriptor(name, PanelMeterElement::class.java, PanelMeterRender::class.java) {
    private val case = obj.getPart("case")
    private val needle = obj.getPart("needle")
    init { voltageLevelColor = VoltageLevelColor.Neutral }

    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player) else LRDU.Down
    override fun modelTurn(side: Direction, front: LRDU) = front

    /** Full scale of each range, in V or A. */
    val ranges = if (ammeter) doubleArrayOf(5.0, 20.0, 50.0, 200.0) else doubleArrayOf(48.0, 120.0, 240.0, 480.0, 3200.0)
    val defaultRange = 2

    /** [needle] from 0 (bottom of the scale) to 1 (full scale). */
    fun draw(fraction: Float) {
        case?.draw()
        needle?.draw(NEEDLE_ANGLE - 2 * NEEDLE_ANGLE * fraction.coerceIn(-0.03f, 1.05f), 1f, 0f, 0f)
    }

    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(0f)

    fun unit(value: Double) = if (ammeter) Meters.amps(value) else Meters.volts(value)

    override fun addInformation(itemStack: ItemStack, entityPlayer: Player?, list: MutableList<String>, par4: Boolean) {
        super.addInformation(itemStack, entityPlayer, list, par4)
        if (ammeter) list.addAll(tr("Measures the current through it:\nfront in, back out.").split("\n"))
        else list.addAll(tr("Measures the voltage of the cable\nat its front, from ground.").split("\n"))
        list.add(tr("Use it with an empty hand to change its range."))
    }

    companion object {
        /** The needle swings from +[NEEDLE_ANGLE] (empty, at the left) to -[NEEDLE_ANGLE] (full scale). */
        const val NEEDLE_ANGLE = 48f
        const val VOLTMETER_ID = 5504
        const val AMMETER_ID = 5505
    }
}

class PanelMeterElement(sixNode: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(sixNode, side, descriptor), TelemetryDevice {
    private val desc = descriptor as PanelMeterDescriptor

    val aLoad = NbtElectricalLoad("aLoad")
    val bLoad = NbtElectricalLoad("bLoad")
    /** The ammeter's shunt; the voltmeter has none. */
    private val shunt = Resistor(aLoad, bLoad)
    var range = desc.defaultRange
        private set
    private var shown = Float.NaN
    private var timer = 0.0

    init {
        electricalLoadList.add(aLoad)
        electricalComponentList.add(Resistor(aLoad, null).setR(VOLTMETER_RESISTANCE))
        if (desc.ammeter) {
            electricalLoadList.add(bLoad)
            electricalComponentList.add(shunt)
        }
        slowProcessList.add(IProcess { dt ->
            timer += dt
            if (timer < PUBLISH_PERIOD) return@IProcess
            timer = 0.0
            val f = fraction()
            if (shown.isNaN() || abs(f - shown) > 0.004f) {
                shown = f
                needPublish()
            }
        })
    }

    val reading get() = if (desc.ammeter) shunt.current else aLoad.u
    val fullScale get() = desc.ranges[range]

    override fun telemetry() = DeviceTelemetry(label.ifEmpty { desc.name },
        if (desc.ammeter) mapOf("current_a" to reading, "scale_a" to fullScale)
        else mapOf("voltage_v" to reading, "scale_v" to fullScale), "measuring")

    /** Where the needle points: the size of the reading over full scale. */
    fun fraction() = (abs(Utils.finiteOr(reading, 0.0)) / fullScale).coerceAtMost(1.05).toFloat()

    override fun getElectricalLoad(lrdu: LRDU): ElectricalLoad? = when {
        lrdu == front -> aLoad
        desc.ammeter && lrdu == front.inverse() -> bLoad
        else -> null
    }

    override fun getThermalLoad(lrdu: LRDU): ThermalLoad? = null

    override fun getConnectionMask(lrdu: LRDU): Int =
        if (getElectricalLoad(lrdu) != null) NodeBase.maskElectricalPower else 0

    override fun initialize() {
        aLoad.rs = SHUNT_RESISTANCE
        bLoad.rs = SHUNT_RESISTANCE
        shunt.r = SHUNT_RESISTANCE
    }

    override fun onBlockActivated(entityPlayer: Player, side: Direction, vx: Float, vy: Float, vz: Float): Boolean {
        if (super.onBlockActivated(entityPlayer, side, vx, vy, vz)) return true
        if (!entityPlayer.mainHandItem.isEmpty || !entityPlayer.mayBuild() ||
            !entityPlayer.level().mayInteract(entityPlayer, coordonate.pos())) return false
        range = (range + 1) % desc.ranges.size
        entityPlayer.sendOverlayMessage(Component.literal(tr("Range: %1$", desc.unit(fullScale))))
        shown = Float.NaN
        needPublish()
        return true
    }

    override fun multiMeterString(): String =
        if (desc.ammeter) Utils.plotAmpere("I:", reading) else Utils.plotVolt("U:", reading)

    override fun thermoMeterString() = ""

    override fun getWaila(): Map<String, String> {
        val info = LinkedHashMap<String, String>()
        info[tr("Reading")] = desc.unit(reading)
        info[tr("Range")] = desc.unit(fullScale)
        return info
    }

    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        try {
            stream.writeFloat(fraction())
            stream.writeByte(range)
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        if (nbt.contains("range")) range = nbt.getIntOr("range", desc.defaultRange).coerceIn(0, desc.ranges.size - 1)
    }

    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        nbt.putInt("range", range)
    }

    companion object {
        const val VOLTMETER_RESISTANCE = 1e8
        const val SHUNT_RESISTANCE = 1e-3
        const val PUBLISH_PERIOD = 0.2
    }
}

class PanelMeterRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor) {
    private val desc = descriptor as PanelMeterDescriptor
    /** The needle eases towards the reading, as a damped movement does. */
    private val needle = SlewLimiter(NEEDLE_SPEED)

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        desc.draw(needle.position)
    }

    override fun refresh(deltaT: Float) {
        super.refresh(deltaT)
        needle.step(deltaT)
    }

    override fun publishUnserialize(stream: DataInputStream) {
        super.publishUnserialize(stream)
        try {
            needle.target = stream.readFloat()
            stream.readByte()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun getCableRender(lrdu: LRDU): CableRenderDescriptor? =
        if (lrdu == front || (desc.ammeter && lrdu == front.inverse())) ElnDeviceRegistry.meduimVoltageCableDescriptor.render else null

    companion object {
        const val NEEDLE_SPEED = 1.5f
    }
}
