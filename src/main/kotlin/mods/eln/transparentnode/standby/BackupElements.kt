package mods.eln.transparentnode.standby

import mods.eln.i18n.I18N.tr
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.gui.ElnNodeMenu
import net.minecraft.server.level.ServerPlayer
import mods.eln.misc.Direction
import mods.eln.misc.Coordonate
import mods.eln.misc.GhostPowerNode
import mods.eln.misc.LRDU
import mods.eln.misc.Utils
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.transparent.*
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalGateInput
import mods.eln.sim.nbt.NbtElectricalGateOutput
import mods.eln.sim.nbt.NbtElectricalGateOutputProcess
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.BatteryTerminal
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.transfer.fluid.FluidUtil
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

abstract class BackupElement(node: TransparentNode,descriptor: TransparentNodeDescriptor) : TransparentNodeElement(node,descriptor) {
    private val backupInventory=TransparentNodeElementInventory(0,1,this)
    override fun getInventory()=backupInventory
    init { slowProcessList.add(NodePeriodicPublishProcess(node,.5,0.0)) }
    override fun hasGui()=true
    override fun thermoMeterString(side: Direction): String?=null
    override fun initialize() { connect() }
    override fun onBlockActivated(player: Player,side: Direction,vx: Float,vy: Float,vz: Float)=false
    override fun getThermalLoad(side: Direction,lrdu: LRDU): mods.eln.sim.ThermalLoad? = null
    override fun getConnectionMask(side: Direction,lrdu: LRDU)=if(getElectricalLoad(side,lrdu)!=null)NodeBase.maskElectricalPower else 0
    abstract fun settings(nbt: CompoundTag)
    abstract fun writeSettings(nbt: CompoundTag)
    override fun readFromNBT(nbt: CompoundTag) { super.readFromNBT(nbt);settings(nbt) }
    override fun writeToNBT(nbt: CompoundTag) { super.writeToNBT(nbt);writeSettings(nbt) }
    override fun readItemStackNBT(nbt: CompoundTag?) { if(nbt!=null)settings(nbt) }
    override fun getItemStackNBT()=CompoundTag().also(::writeSettings)
    open fun writeConfigTool(compound: CompoundTag,invoker: Player) { writeSettings(compound) }
    open fun readConfigTool(compound: CompoundTag,invoker: Player) { settings(compound);needPublish() }
}

class AtsElement(node: TransparentNode,descriptor: TransparentNodeDescriptor) : BackupElement(node,descriptor), Lockable, TelemetryDevice, RemoteSwitch {
    override val lockout = Lockout()
    val unit=AtsUnit(this) { closed ->
        if(serverWorld()!=null)play(mods.eln.sound.SoundCommand(
            if(closed)"eln:circuit_breaker_close" else "eln:circuit_breaker_open")
            .smallRange().mulVolume(.45f,if(closed)1.1f else 1.2f))
    }
    private fun serverWorld()=node?.coordonate?.world() as? ServerLevel
    var lastReset="";private set
    var resetCount=0;private set
    fun resetLinkedGenerators(world: Any,tick: Long): StandbyLink.ResetResult {
        val result=unit.resetLinkedGenerators(world,tick)
        lastReset=when { unit.channel.isBlank()->"UNLINKED";result.linked==0->"MISSING";result.reset==0->"READY";else->"RESET" }
        resetCount=result.reset
        needPublish();return result
    }
    private fun withdraw() { serverWorld()?.let { StandbyLink.remove(it,this) } }
    init { slowProcessList.add(IProcess { serverWorld()?.let { StandbyLink.update(it,this,unit.channel,it.gameTime,unit.control.request && unit.enabled) } }) }
    override fun lockoutChanged() {
        unit.setLocked(lockout.isLocked)
        withdraw()
        needPublish()
    }
    override fun setRemoteClosed(closed: Boolean): Boolean {
        if (closed && (lockout.isLocked || unit.control.mode == TransferMode.OFF || unit.control.backupFault)) return false
        if (unit.enabled != closed) { withdraw(); unit.setEnabled(closed) }
        return true
    }
    override fun telemetry() = DeviceTelemetry(label.ifEmpty { descriptor.name },
        mapOf("mains_v" to unit.mains.u, "backup_v" to unit.backup.u, "output_v" to unit.output.u, "power_w" to unit.watts),
        unit.status.lowercase(java.util.Locale.ROOT), unit.control.backupFault)
    override fun onBlockActivated(player: Player, side: Direction, vx: Float, vy: Float, vz: Float) =
        Lockout.tryUse(this, coordonate(), player)
    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt)
        lockout.writeToNBT(nbt)
    }
    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt)
        lockout.readFromNBT(nbt)
        unit.setLocked(lockout.isLocked)
    }
    private val cabinet get()=transparentNodeDescriptor as BackupDescriptor
    override fun onNeighborBlockChange() { super.onNeighborBlockChange();cabinet.checkWallSupport(this) }
    override fun getElectricalLoad(side: Direction,lrdu: LRDU)=if(!cabinet.acceptsCable(front,side,lrdu))null else when(side) {
        front.left() -> unit.mains
        front.right() -> unit.output
        (if(cabinet.wallMounted)Direction.YN else front.inverse) -> unit.backup
        else -> null
    }
    override fun disconnectJob() { withdraw();unit.reset(false);super.disconnectJob() }
    override fun settings(nbt: CompoundTag) { withdraw();unit.read(nbt);lastReset="";resetCount=0 }
    override fun writeSettings(nbt: CompoundTag)=unit.write(nbt)
    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer): Byte {
        if (!DeviceControl.authorizedMenu(player, coordonate().pos(), ElnNodeMenu.TRANSPARENT)) return 0
        return networkUnserialize(stream)
    }
    override fun networkUnserialize(stream: DataInputStream): Byte {
        val id=super.networkUnserialize(stream)
        try {
            when(id.toInt()) {
                80 -> { if(unit.setVoltage(stream.readDouble()))withdraw() }
                81 -> { withdraw();unit.channel=StandbyLink.channel(stream.readUTF());unit.reset();lastReset="";resetCount=0 }
                82 -> { withdraw();unit.setEnabled(!unit.enabled) }
                83 -> if (!lockout.isLocked) serverWorld()?.let { resetLinkedGenerators(it,it.gameTime) }
                84 -> {
                    withdraw()
                    unit.setMode(TransferMode.entries[(unit.control.mode.ordinal + 1) % TransferMode.entries.size])
                }
                85 -> {
                    val setting = stream.readUnsignedByte()
                    val value = stream.readDouble()
                    val control = unit.control
                    val changed = when (setting) {
                        0 -> unit.configure(value, control.transferDelay, control.retransferDelay)
                        1 -> unit.configure(control.tolerance, value, control.retransferDelay)
                        2 -> unit.configure(control.tolerance, control.transferDelay, value)
                        else -> false
                    }
                    if (changed) withdraw()
                }
            }
        } catch(_: IOException) {}
        needPublish();return id
    }
    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        BackupDisplay().apply {
            target=unit.nominal;channel=unit.channel;status=unit.status;mode=if(unit.enabled)0 else 2
            mains=unit.mains.u;backup=unit.backup.u;output=unit.output.u;watts=unit.watts;request=unit.control.request
            resetResult=lastReset;resetCount=this@AtsElement.resetCount
            transferMode=unit.control.mode.ordinal; tolerance=unit.control.tolerance
            transferDelay=unit.control.transferDelay; retransferDelay=unit.control.retransferDelay
            connections=node!!.lrduCubeMask.getTranslate(cabinet.connectionPlane(front))
        }.write(stream)
    }
    override fun multiMeterString(side: Direction)=tr("Mains: %1$; generator: %2$; output: %3$",Utils.plotVolt("",unit.mains.u),Utils.plotVolt("",unit.backup.u),Utils.plotVolt("",unit.output.u))
    override fun getWaila()=linkedMapOf(tr("Transfer switch") to backupStatus(unit.status),tr("Output voltage") to Utils.plotVolt("",unit.output.u),tr("Wireless channel") to unit.channel).also {
        if (lockout.isLocked) it[tr("Lockout")] = lockout.describe()
    }
}

class StandbyGeneratorElement(node: TransparentNode,descriptor: TransparentNodeDescriptor) :
    BackupElement(node,descriptor), GeneratorPeer, TelemetryDevice, RemoteSwitch, Lockable {
    override fun publish()=needPublish()
    override val unit=StandbyGeneratorUnit(this,(descriptor as BackupDescriptor).tier)
    private val diesel get() = unit.tier.diesel != null
    override val lockout = Lockout()
    private val charge = if (diesel) DieselControl() else null
    private val startSignal = if (diesel) NbtElectricalGateInput("dieselStart") else null
    private val runningSignal = if (diesel) NbtElectricalGateOutput("dieselRunning") else null
    private val runningDriver = runningSignal?.let { NbtElectricalGateOutputProcess("dieselStatus", it) }
    val batteryReturn = if (diesel) NbtElectricalLoad("dieselReturn").apply { rs = .000001 } else null
    private var rearTerminal: GhostPowerNode? = null
    init {
        if (diesel) {
            electricalLoadList.addAll(listOfNotNull(startSignal, runningSignal, batteryReturn))
            electricalComponentList.add(requireNotNull(runningDriver))
            electricalComponentList.add(Resistor(requireNotNull(batteryReturn), null).setR(.0001))
        }
        slowProcessList.add(IProcess { dt ->
            val world=node?.coordonate?.world() as? ServerLevel
            if(world!=null)StandbyLink.updateGenerator(world,this,world.gameTime)
            unit.requested=startSignal?.stateHigh() == true || world!=null && StandbyLink.requested(world,unit.channel,world.gameTime)
            if (charge != null && unit.mode == StandbyMode.BATTERY && !lockout.isLocked) {
                val returns = BatteryTerminal.connectedTerminals(requireNotNull(batteryReturn)).toSet()
                val banks = BatteryTerminal.connectedTerminals(unit.output).mapNotNull { pin ->
                    val bank = pin.owner as? AdvancedBatteryElement ?: return@mapNotNull null
                    bank.takeIf { pin === it.plus && it.minus in returns && it.industrial && it.enabled &&
                        !it.lockout.isLocked && it.fault.isEmpty() }
                }
                unit.batteryTarget = banks.minOfOrNull { it.bank.profile.voltageAt(1.005) }
                    ?.coerceIn(unit.nominal, unit.nominal * 1.16) ?: unit.nominal
                unit.batteryDemand = charge.charge(dt, banks, unit.watts, unit.maxWatts)
            } else {
                charge?.reset()
                unit.batteryDemand = false
            }
            runningDriver?.state(unit.running)
        })
    }
    override fun initialize() {
        if (batteryReturn != null) {
            rearTerminal?.onBreakBlock()
            rearTerminal = GhostPowerNode(coordonate(),front,Coordonate(2,0,0,0)) { side, edge ->
                batteryReturn.takeIf { side == front.inverse && edge == LRDU.Down }
            }.also { it.initialize() }
        }
        super.initialize()
    }
    override fun onBreakElement() {
        super.onBreakElement()
        rearTerminal?.onBreakBlock()
        rearTerminal = null
    }
    override fun getElectricalLoad(side: Direction,lrdu: LRDU) = if (lrdu != LRDU.Down) null else if (diesel) {
        when (side) {
            front -> unit.output
            front.left() -> startSignal
            front.right() -> runningSignal
            else -> null
        }
    } else if (side == front.left() || side == front.right()) unit.output else null
    override fun getConnectionMask(side: Direction, lrdu: LRDU): Int =
        when (val pin = getElectricalLoad(side, lrdu)) {
            null -> 0
            startSignal, runningSignal -> NodeBase.maskElectricalGate
            else -> super.getConnectionMask(side, lrdu)
        }
    override fun getFluidHandler()=(unit.fuel as StandbyTank).tank
    override fun connectJob() { super.connectJob();unit.attach(mods.eln.Eln.simulator.mna) }
    override fun disconnectJob() { (node?.coordonate?.world() as? ServerLevel)?.let { StandbyLink.removeGenerator(it,this) };unit.requested=false;unit.detach();super.disconnectJob() }
    override fun settings(nbt: CompoundTag)=unit.read(nbt)
    override fun writeSettings(nbt: CompoundTag)=unit.write(nbt)
    // Copying settings must never duplicate tank contents.
    override fun writeConfigTool(compound: CompoundTag,invoker: Player) {
        compound.putDouble("standbyVoltage",unit.nominal);compound.putInt("standbyMode",unit.mode.ordinal);compound.putString("standbyChannel",unit.channel)
    }
    override fun readConfigTool(compound: CompoundTag,invoker: Player) {
        if(compound.contains("standbyVoltage"))unit.setVoltage(compound.getDoubleOr("standbyVoltage", 0.0))
        unit.channel=StandbyLink.channel(compound.getStringOr("standbyChannel", ""));needPublish()
    }
    override fun onBlockActivated(player: Player,side: Direction,vx: Float,vy: Float,vz: Float): Boolean {
        if (diesel && Lockout.tryUse(this, coordonate(), player)) return true
        return FluidUtil.interactWithFluidHandler(player,InteractionHand.MAIN_HAND,node?.coordonate?.pos(),(unit.fuel as StandbyTank).tank,null)
    }
    override fun lockoutChanged() { unit.locked = lockout.isLocked; needPublish() }
    override fun setRemoteClosed(closed: Boolean): Boolean {
        if (!diesel || closed && (lockout.isLocked || unit.fault.isNotEmpty() || unit.fuel.availableJoules <= 0)) return false
        val mode = if (closed) StandbyMode.MANUAL else StandbyMode.OFF
        if (unit.mode != mode) {
            unit.stop()
            unit.mode = mode
        }
        needPublish()
        return true
    }
    override fun telemetry() = DeviceTelemetry(label.ifBlank { descriptor.name },
        mapOf("voltage_v" to unit.output.u, "current_a" to unit.source.current.coerceAtLeast(0.0),
            "power_w" to unit.watts, "fuel_mb" to unit.fuel.availableMb, "rated_power_w" to unit.maxWatts),
        unit.status.lowercase(java.util.Locale.ROOT), unit.fault.isNotEmpty() || unit.locked)
    override fun writeToNBT(nbt: CompoundTag) { super.writeToNBT(nbt); if (diesel) lockout.writeToNBT(nbt) }
    override fun readFromNBT(nbt: CompoundTag) { super.readFromNBT(nbt); if (diesel) { lockout.readFromNBT(nbt); lockoutChanged() } }
    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer): Byte {
        if (diesel && !DeviceControl.authorizedMenu(player, coordonate().pos(), ElnNodeMenu.TRANSPARENT)) return 0
        return networkUnserialize(stream)
    }
    override fun networkUnserialize(stream: DataInputStream): Byte {
        val id=super.networkUnserialize(stream)
        try {
            when(id.toInt()) {
                80 -> unit.setVoltage(stream.readDouble())
                81 -> { unit.channel=StandbyLink.channel(stream.readUTF());unit.requested=false;unit.stop() }
                82 -> if (!lockout.isLocked) {
                    val modes = if (diesel) StandbyMode.entries.size else 3
                    unit.mode=StandbyMode.entries[(unit.mode.ordinal+1)%modes]
                    if (diesel || unit.mode==StandbyMode.OFF) unit.stop()
                }
                83 -> if (!lockout.isLocked) unit.reset()
            }
        } catch(_: IOException) {}
        needPublish();return id
    }
    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        BackupDisplay().apply {
            target=unit.nominal;channel=unit.channel;status=unit.status;mode=unit.mode.ordinal;output=unit.output.u
            watts=unit.watts;fuel=unit.fuel.availableMb;request=unit.requested;connections=node!!.lrduCubeMask.getTranslate(Direction.YN)
        }.write(stream)
    }
    override fun multiMeterString(side: Direction)=Utils.plotVolt("U:",unit.output.u)+Utils.plotPower("P:",unit.watts)
    override fun getWaila()=linkedMapOf(tr("Generator") to backupStatus(unit.status),tr("Fuel") to tr("%1$ / %2$ mB",unit.fuel.availableMb.toInt(),unit.fuel.capacity),tr("Output power") to Utils.plotPower("",unit.watts))
}
