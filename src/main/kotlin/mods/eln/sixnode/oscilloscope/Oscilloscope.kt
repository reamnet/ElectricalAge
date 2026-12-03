package mods.eln.sixnode.oscilloscope

import mods.eln.api.Meters
import mods.eln.cable.CableRenderDescriptor
import mods.eln.gl.GL11
import mods.eln.gui.ElnNodeMenu
import mods.eln.i18n.I18N.tr
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.TelemetryDevice
import mods.eln.misc.*
import mods.eln.node.NodeBase
import mods.eln.node.six.*
import mods.eln.registry.ElnDeviceRegistry
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalLoad
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.math.*

// Donor Oscilloscope.kt, LGPL v3. Native 26.3 registration, rendering and packet admission.
class ScopeTrace(val points: Int) {
    private val channels = Array(2) { DoubleArray(points) }
    var count = 0
        private set
    var head = 0
        private set
    private val sums = DoubleArray(2)
    private var samples = 0

    /** Adds a sample; every [perPoint] samples become one point. */
    fun sample(a: Double, b: Double, perPoint: Int) {
        sums[0] += Utils.finiteOr(a, 0.0)
        sums[1] += Utils.finiteOr(b, 0.0)
        if (++samples < perPoint) return
        for (c in 0..1) {
            channels[c][head] = sums[c] / samples
            sums[c] = 0.0
        }
        samples = 0
        head = (head + 1) % points
        if (count < points) count++
    }

    /** Point [i] from the oldest (0) to the newest (count - 1). */
    fun get(channel: Int, i: Int): Double = channels[channel][(head - count + i + points) % points]

    fun clear() {
        count = 0
        head = 0
        samples = 0
        sums.fill(0.0)
    }

    /** A 1-2-5 full scale for the largest value of [channel], so the trace fills between half and all of the screen. */
    fun scale(channel: Int): Double {
        var peak = 0.0
        for (i in 0 until count) peak = max(peak, abs(get(channel, i)))
        return niceScale(peak)
    }

    companion object {
        fun niceScale(peak: Double): Double {
            if (!(peak > 1e-6)) return 1.0
            val decade = 10.0.pow(Math.floor(log10(peak)))
            for (m in doubleArrayOf(1.0, 2.0, 5.0, 10.0)) if (peak <= m * decade) return m * decade
            return 10 * decade
        }
    }
}

class OscilloscopeDescriptor(name: String, obj: Obj3D) :
    SixNodeDescriptor(name, OscilloscopeElement::class.java, OscilloscopeRender::class.java) {
    private val case = obj.getPart("case")
    private val power = obj.getPart("ledpower")
    init { voltageLevelColor = VoltageLevelColor.Neutral }
    override fun getFrontFromPlace(side: Direction, player: Player): LRDU =
        if (side.isY) super.getFrontFromPlace(side, player) else LRDU.Left
    override fun modelTurn(side: Direction, front: LRDU) = front
    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(false)
    fun draw(running: Boolean) {
        case?.draw()
        if (running) UtilsClient.drawLight(power) else power?.draw()
    }


    override fun addInformation(itemStack: ItemStack, entityPlayer: Player?, list: MutableList<String>, par4: Boolean) {
        super.addInformation(itemStack, entityPlayer, list, par4)
        list.addAll(tr("Plots two voltages over time on its screen.\nProbe power or signal cables; for a current,\nprobe the output of a current sensor.").split("\n"))
        list.add(tr("Front: channel 1 (yellow). Back: channel 2 (blue)."))
        list.add(tr("Samples at the rate of the simulation."))
    }

    /** Draws the traces on the screen; the screen's corners come from script/blender_models/switchgear.py. */
    fun drawTraces(values: Array<ByteArray>, count: Int) {
        if (count < 2) return
        GL11.glDisable(GL11.GL_TEXTURE_2D)
        UtilsClient.disableLight()
        val colours = arrayOf(floatArrayOf(1f, 0.9f, 0.25f), floatArrayOf(0.35f, 0.85f, 1f))
        val mid = (SCREEN_Y0 + SCREEN_Y1) / 2
        val half = (SCREEN_Y1 - SCREEN_Y0) / 2 * 0.92f
        for (c in values.indices) {
            val col = colours[c]
            GL11.glColor4f(col[0], col[1], col[2], 1f)
            val x = SCREEN_X + 0.001f * (c + 1)
            // The newest sample at the right of the screen as it hangs on a wall (-z), the oldest towards the left.
            fun z(i: Int) = SCREEN_Z0 + (SCREEN_Z1 - SCREEN_Z0) * (count - 1 - i) / (POINTS - 1)
            fun y(i: Int) = mid + values[c][i] / 127f * half
            // A quad per segment, as wide across the segment as along a flat one, so steep edges show too. The
            // corners go so that it faces out of the screen and isn't culled.
            GL11.glBegin(GL11.GL_QUADS)
            for (i in 0 until count - 1) {
                val z0 = z(i)
                val y0 = y(i)
                val z1 = z(i + 1)
                val y1 = y(i + 1)
                val len = Math.hypot((z1 - z0).toDouble(), (y1 - y0).toDouble()).toFloat().coerceAtLeast(1e-6f)
                val nz = -(y1 - y0) / len * LINE
                val ny = (z1 - z0) / len * LINE
                // Extend each segment a little along itself, so the joints have no gaps.
                val ez = (z1 - z0) / len * LINE * 0.5f
                val ey = (y1 - y0) / len * LINE * 0.5f
                GL11.glVertex3f(x, y0 - ny - ey, z0 - nz - ez)
                GL11.glVertex3f(x, y0 + ny - ey, z0 + nz - ez)
                GL11.glVertex3f(x, y1 + ny + ey, z1 + nz + ez)
                GL11.glVertex3f(x, y1 - ny + ey, z1 - nz + ez)
            }
            GL11.glEnd()
        }
        GL11.glColor4f(1f, 1f, 1f, 1f)
        UtilsClient.enableLight()
        GL11.glEnable(GL11.GL_TEXTURE_2D)
    }

    companion object {
        const val ID = 5248
        const val POINTS = 120
        const val SCREEN_X = 0.2605f
        const val SCREEN_Y0 = -0.2f
        const val SCREEN_Y1 = 0.24f
        const val SCREEN_Z0 = -0.15f
        const val SCREEN_Z1 = 0.4f
        const val LINE = 0.006f
        /** Seconds across the screen. */
        val TIME_BASES = doubleArrayOf(6.0, 12.0, 30.0, 60.0, 120.0, 300.0)
    }
}

class OscilloscopeElement(sixNode: SixNode, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElement(sixNode, side, descriptor), TelemetryDevice {

    val probe1 = NbtElectricalLoad("probe1")
    val probe2 = NbtElectricalLoad("probe2")
    val trace = ScopeTrace(OscilloscopeDescriptor.POINTS)
    var timeBase = 0
    var running = true
    private var publishTimer = 0.0

    init {
        electricalLoadList.add(probe1)
        electricalLoadList.add(probe2)
        electricalComponentList.add(Resistor(probe1, null).pullDown())
        electricalComponentList.add(Resistor(probe2, null).pullDown())
        electricalProcessList.add(IProcess { dt ->
            if (!running || !dt.isFinite() || dt <= 0.0) return@IProcess
            val seconds = OscilloscopeDescriptor.TIME_BASES[timeBase]
            val perPoint = max(1, (seconds / OscilloscopeDescriptor.POINTS / dt).roundToInt())
            trace.sample(probe1.u, probe2.u, perPoint)
        })
        slowProcessList.add(IProcess { dt ->
            publishTimer += dt
            if (publishTimer >= PUBLISH_PERIOD && running) {
                publishTimer = 0.0
                needPublish()
            }
        })
    }

    override fun initialize() {
        ElnDeviceRegistry.applySmallRs(probe1)
        ElnDeviceRegistry.applySmallRs(probe2)
    }

    override fun getElectricalLoad(lrdu: LRDU): ElectricalLoad? = when (lrdu) {
        front -> probe1
        front.inverse() -> probe2
        else -> null
    }

    override fun getConnectionMask(lrdu: LRDU): Int = when (lrdu) {
        front, front.inverse() -> NodeBase.maskElectricalAll
        else -> 0
    }

    override fun getThermalLoad(lrdu: LRDU) = null
    override fun thermoMeterString() = ""

    override fun multiMeterString(): String = Utils.plotVolt("CH1:", probe1.u) + Utils.plotVolt("CH2:", probe2.u)

    override fun getWaila(): Map<String, String> = linkedMapOf(
        tr("Channel 1") to Meters.volts(probe1.u) + " / " + Meters.volts(trace.scale(0)),
        tr("Channel 2") to Meters.volts(probe2.u) + " / " + Meters.volts(trace.scale(1)),
        tr("Time across screen") to Utils.plotTime("", OscilloscopeDescriptor.TIME_BASES[timeBase]),
        tr("Running") to if (running) tr("Yes") else tr("No")
    )

    override fun hasGui() = true

    override fun telemetry() = DeviceTelemetry(label.ifEmpty { sixNodeElementDescriptor.name },
        mapOf("channel_1_v" to probe1.u, "channel_2_v" to probe2.u), if (running) "running" else "held")

    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        try {
            stream.writeByte(timeBase)
            stream.writeBoolean(running)
            stream.writeShort(trace.count)
            for (c in 0..1) {
                val scale = trace.scale(c)
                stream.writeFloat(scale.toFloat())
                for (i in 0 until trace.count) {
                    stream.writeByte((trace.get(c, i) / scale * 127).roundToInt().coerceIn(-127, 127))
                }
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer) {
        if (!DeviceControl.authorizedMenu(player, coordonate.pos(), ElnNodeMenu.SIX, slot)) return
        try {
            when (stream.readByte().toInt()) {
                NEXT_TIME_BASE -> {
                    timeBase = (timeBase + 1) % OscilloscopeDescriptor.TIME_BASES.size
                    trace.clear()
                }
                TOGGLE_RUN -> running = !running
                CLEAR -> trace.clear()
            }
            needPublish()
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        timeBase = nbt.getByteOr("timeBase", 0).toInt().coerceIn(0, OscilloscopeDescriptor.TIME_BASES.size - 1)
        running = nbt.getBooleanOr("running", true)
    }

    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        nbt.putByte("timeBase", timeBase.toByte())
        nbt.putBoolean("running", running)
    }

    companion object {
        const val PUBLISH_PERIOD = 0.25
        const val NEXT_TIME_BASE = 1
        const val TOGGLE_RUN = 2
        const val CLEAR = 3
    }
}

class OscilloscopeRender(entity: SixNodeEntity, side: Direction, descriptor: SixNodeDescriptor) :
    SixNodeElementRender(entity, side, descriptor) {
    private val desc = descriptor as OscilloscopeDescriptor
    val values = Array(2) { ByteArray(OscilloscopeDescriptor.POINTS) }
    val scales = FloatArray(2)
    var count = 0
    var timeBase = 0
    var running = true

    override fun draw() {
        super.draw()
        front.glRotateOnX()
        desc.draw(running)
        desc.drawTraces(values, count)
    }

    override fun publishUnserialize(stream: DataInputStream) {
        super.publishUnserialize(stream)
        try {
            timeBase = stream.readByte().toInt()
            running = stream.readBoolean()
            count = stream.readShort().toInt().coerceIn(0, OscilloscopeDescriptor.POINTS)
            for (c in 0..1) {
                scales[c] = stream.readFloat()
                for (i in 0 until count) values[c][i] = stream.readByte()
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    override fun getCableRender(lrdu: LRDU): CableRenderDescriptor? = when (lrdu) {
        front, front.inverse() -> ElnDeviceRegistry.signalCableDescriptor.render
        else -> null
    }

}
