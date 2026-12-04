// Adapted from donor transparentnode/combiner/StringCombiner.kt, aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.transparentnode.renewable

import mods.eln.Eln
import mods.eln.gl.GL11
import mods.eln.ghost.GhostGroup
import mods.eln.i18n.I18N
import mods.eln.i18n.I18N.tr
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.misc.Coordonate
import mods.eln.misc.Direction
import mods.eln.misc.GhostPowerNode
import mods.eln.misc.LRDU
import mods.eln.misc.Utils
import mods.eln.misc.UtilsClient
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeDescriptor
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.node.transparent.TransparentNodeElementRender
import mods.eln.node.transparent.TransparentNodeEntity
import mods.eln.sim.IProcess
import mods.eln.sim.ThermalLoad
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sound.SoundCommand
import mods.eln.transparentnode.standby.TransferContact
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlin.math.abs

class StringCombinerDescriptor(name: String, val wide: Boolean) :
    TransparentNodeDescriptor(name, StringCombinerElement::class.java, StringCombinerRender::class.java) {
    private val model = requireNotNull(Eln.obj.getObj(if (wide) "recombiner" else "stringcombiner"))
    val inputs = if (wide) 4 else 3
    val stringRating = if (wide) 48.0 else 16.0
    private val lamps = List(inputs) { model.getPart("lamp$it") }
    private val handles = List(inputs) { model.getPart("handle$it") }

    init {
        if (wide) ghostGroup = GhostGroup().apply { addElement(0, 0, 1) }
    }

    fun draw(front: Direction, closed: BooleanArray) {
        GL11.glPushMatrix()
        try {
            front.glRotateXnRef()
            model.getPart("main")?.draw()
            for (i in 0 until inputs) {
                handles[i]?.draw(if (closed[i]) -35f else 35f, 0f, 0f, 1f)
                if (closed[i]) UtilsClient.drawLight(lamps[i])
                else lamps[i]?.draw()
            }
        } finally { GL11.glPopMatrix() }
    }

    override fun hasItemDraw() = true
    override fun drawItem(entity: Boolean) = draw(Direction.ZP, BooleanArray(inputs) { true })
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<String>, advanced: Boolean) {
        lines.add(tr("%1$ inputs; %2$ A each; 600 V maximum", inputs, stringRating.toInt()))
        lines.add(tr("Breakers trip on overload or reverse current. Use an empty hand to switch or reset."))
    }

    companion object {
        @JvmStatic fun register() {
            Eln.transparentNodeItem.addDescriptor((73 shl 6)+5,
                StringCombinerDescriptor(I18N.TR_NAME(I18N.Type.NONE,"String Combiner Box"),false))
            Eln.transparentNodeItem.addDescriptor((73 shl 6)+6,
                StringCombinerDescriptor(I18N.TR_NAME(I18N.Type.NONE,"Recombiner Box"),true))
        }
    }
}

class StringCombinerElement(node: TransparentNode, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElement(node, descriptor), TelemetryDevice, RemoteSwitch, Lockable {
    private val desc = descriptor as StringCombinerDescriptor
    val outLoad = NbtElectricalLoad("outLoad").apply { rs=.000001 }
    val inLoads = List(desc.inputs) { NbtElectricalLoad("inLoad$it").apply { rs=.000001 } }
    private val breakers = inLoads.map { TransferContact(it,outLoad) }
    val closed = BooleanArray(desc.inputs) { true }
    val tripped = BooleanArray(desc.inputs)
    private val overTime = DoubleArray(desc.inputs)
    override val lockout = Lockout()
    private var rightBlock: GhostPowerNode? = null

    init {
        electricalLoadList.addAll(inLoads + outLoad)
        electricalComponentList.addAll(breakers)
        electricalComponentList.addAll((inLoads + outLoad).map { Resistor(it,null).pullDown() })
        electricalProcessList.add(IProcess(::step))
        applyContacts()
    }
    private fun applyContacts() {
        for (i in breakers.indices) breakers[i].closed = closed[i] && !tripped[i] && !lockout.isLocked
    }
    fun current(i: Int) = breakers[i].current

    private fun step(dt: Double) {
        for (i in breakers.indices) {
            if (!breakers[i].closed) continue
            val c = current(i)
            val bad = c > desc.stringRating * OVERLOAD || c < -REVERSE_CURRENT
            overTime[i] = if (bad) overTime[i] + dt else 0.0
            if (overTime[i] > TRIP_TIME || abs(inLoads[i].u) > 660.0 || abs(outLoad.u) > 660.0) {
                closed[i] = false
                tripped[i] = true
                overTime[i] = 0.0
                applyContacts()
                play(SoundCommand("eln:circuit_breaker_open").smallRange())
                needPublish()
            }
        }
    }
    override fun initialize() {
        if (desc.wide) {
            rightBlock?.onBreakBlock()
            rightBlock = GhostPowerNode(coordonate(),front,Coordonate(0,0,1,0)) { side, edge ->
                if (edge != LRDU.Down) null else when (side) {
                    front.inverse -> inLoads[2]
                    front.right() -> inLoads[3]
                    else -> null
                }
            }.also { it.initialize() }
        }
        connect()
    }
    override fun onBreakElement() {
        super.onBreakElement()
        rightBlock?.onBreakBlock()
        rightBlock = null
    }
    override fun getElectricalLoad(side: Direction,lrdu: LRDU) = if (lrdu!=LRDU.Down) null else when (side) {
        front -> outLoad
        front.left() -> inLoads[0]
        front.inverse -> inLoads[1]
        front.right() -> inLoads[2].takeUnless { desc.wide }
        else -> null
    }
    override fun getConnectionMask(side: Direction,lrdu: LRDU) =
        if (getElectricalLoad(side,lrdu)!=null) NodeBase.maskElectricalPower else 0
    override fun getThermalLoad(side: Direction,lrdu: LRDU): ThermalLoad? = null
    override fun thermoMeterString(side: Direction): String? = null
    override fun multiMeterString(side: Direction) = Utils.plotUIP(outLoad.u,breakers.sumOf { it.current })
    override fun lockoutChanged() { if (lockout.isLocked) closed.fill(false); applyContacts(); needPublish() }
    override fun setRemoteClosed(closed: Boolean): Boolean {
        if (closed && (lockout.isLocked || tripped.any { it } || isBurnt)) return false
        this.closed.fill(closed)
        applyContacts()
        needPublish()
        return true
    }
    override fun onBlockActivated(player: Player,side: Direction,vx: Float,vy: Float,vz: Float): Boolean {
        if (Lockout.tryUse(this,coordonate(),player)) return true
        if (player.level().isClientSide || !player.mainHandItem.isEmpty || lockout.isLocked ||
            !player.mayBuild() || !player.level().mayInteract(player,coordonate().pos())) return false
        if (tripped.any { it }) {
            for (i in tripped.indices) if (tripped[i]) {
                tripped[i] = false
                closed[i] = true
            }
            applyContacts()
            player.sendSystemMessage(Component.literal(tr("Tripped strings reset.")))
            needPublish()
        } else setRemoteClosed(!closed.all { it })
        play(SoundCommand(if (closed.any { it }) "eln:circuit_breaker_close" else "eln:circuit_breaker_open").smallRange())
        return true
    }
    override fun telemetry(): DeviceTelemetry {
        val amps = breakers.sumOf { it.current }
        val values = linkedMapOf("voltage_v" to outLoad.u,"current_a" to amps,"power_w" to amps*outLoad.u)
        for (i in breakers.indices) values["string_${i+1}_a"] = current(i)
        val alarm = tripped.any { it }
        val status = when {
            lockout.isLocked -> "locked"
            alarm -> "string_tripped"
            closed.any { it } -> "ready"
            else -> "isolated"
        }
        return DeviceTelemetry(label.ifBlank { desc.name }, values, status, alarm)
    }
    override fun getWaila() = linkedMapOf(tr("Status") to telemetry().state,tr("Output voltage") to Utils.plotVolt("",outLoad.u)).apply {
        for (i in breakers.indices) put(tr("String %1$",i+1),
            if (tripped[i]) tr("Tripped") else if (closed[i]) Utils.plotAmpere("",current(i)) else tr("Off"))
    }
    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        lockout.readFromNBT(nbt)
        for (i in closed.indices) {
            tripped[i] = nbt.getBooleanOr("tripped$i",false)
            closed[i] = nbt.getBooleanOr("closed$i",true) && !tripped[i] && !lockout.isLocked
        }
        applyContacts()
    }
    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        lockout.writeToNBT(nbt)
        for (i in closed.indices) {
            nbt.putBoolean("closed$i",closed[i])
            nbt.putBoolean("tripped$i",tripped[i])
        }
    }
    override fun networkSerialize(out: DataOutputStream) {
        super.networkSerialize(out)
        for (breaker in breakers) out.writeBoolean(breaker.closed)
    }
    companion object {
        const val OVERLOAD = 1.35
        const val REVERSE_CURRENT = 2.0
        const val TRIP_TIME = 1.0
    }
}

class StringCombinerRender(entity: TransparentNodeEntity, descriptor: TransparentNodeDescriptor) :
    TransparentNodeElementRender(entity,descriptor) {
    private val desc = descriptor as StringCombinerDescriptor
    private val closed = BooleanArray(desc.inputs)
    override fun networkUnserialize(input: DataInputStream) {
        super.networkUnserialize(input)
        for (i in closed.indices) closed[i] = input.readBoolean()
    }
    override fun draw() = desc.draw(front,closed)
}
