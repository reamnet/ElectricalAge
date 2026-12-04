package mods.eln.transparentnode.renewable

import mods.eln.Eln
import mods.eln.i18n.I18N.tr
import mods.eln.item.Lockable
import mods.eln.item.Lockout
import mods.eln.gui.ElnNodeMenu
import mods.eln.misc.*
import mods.eln.node.DeviceControl
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeBase
import mods.eln.node.NodePeriodicPublishProcess
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.transparent.*
import mods.eln.sim.IProcess
import mods.eln.sim.PhysicalConstant
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtThermalLoad
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.BatteryTerminal
import mods.eln.transparentnode.offgrid.InverterCharger
import mods.eln.transparentnode.offgrid.IslandMode
import mods.eln.transparentnode.standby.StandbyLink
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

class SolarElement(node: TransparentNode,descriptor: TransparentNodeDescriptor) :
    TransparentNodeElement(node,descriptor), TelemetryDevice, RemoteSwitch, Lockable {
    private val cabinet = descriptor as RenewableDescriptor
    val profile = cabinet.profile
    val ac = if (profile?.managed == true) InverterCharger(this, true, profile) else null
    val unit=SolarPowerUnit(this, cabinet.kind==RenewableKind.HYBRID && profile == null, profile?.managed == true, profile, ac?.grid)
    override val lockout = Lockout()
    private val thermal = ac?.thermal ?: profile?.let { NbtThermalLoad("inverterHeat").apply { C=40_000.0;Rp=.035;Rs=.1;setAsSlow() } }
    private var generatorChannel = ""
    private var generatorWanted = false
    private var bankTerminals: GhostPowerNode? = null
    private var connectedBanks = emptyList<AdvancedBatteryElement>()
    private val solarInventory=TransparentNodeElementInventory(0,1,this)
    override fun getInventory()=solarInventory
    init {
        slowProcessList.add(NodePeriodicPublishProcess(node,.5,0.0))
        if (ac != null) {
            electricalComponentList.add(Resistor(unit.output, ac.dc).setR(.002))
            electricalComponentList.add(Resistor(unit.batteryReturn, ac.negative).setR(.002))
            electricalProcessList.add(IProcess {
                ac.solarCharging=unit.outputWatts>25
                unit.exportRequested=ac.mode==IslandMode.EXPORT
            })
            slowProcessList.add(IProcess { updateGeneratorDemand() })
        } else if (thermal != null) thermalLoadList.add(thermal)
        if (thermal != null) electricalProcessList.add(IProcess { thermal.moveEnergyTo(unit.heatWatts * it) })
    }
    private fun serverWorld() = node?.coordonate?.world() as? ServerLevel
    private fun updateGeneratorDemand() {
        val bankPort = ac ?: return
        val world = serverWorld() ?: return
        val returns = BatteryTerminal.connectedTerminals(bankPort.negative).toSet()
        val banks = BatteryTerminal.connectedTerminals(bankPort.dc).mapNotNull { pin ->
            val bank = pin.owner as? AdvancedBatteryElement ?: return@mapNotNull null
            bank.takeIf { pin === it.plus && it.minus in returns && it.enabled && it.fault.isEmpty() &&
                it.bank.profile.voltage == profile?.batteryVoltage }
        }
        connectedBanks = banks
        generatorWanted = bankPort.enabled && bankPort.mode != IslandMode.OFF_GRID && banks.isNotEmpty() &&
            if (generatorWanted) banks.any { it.bank.charge < .90 }
            else !InverterGridControl.gridVoltage(bankPort.grid.u, bankPort.target) && banks.any { it.bank.charge < .20 }
        StandbyLink.update(world,this,generatorChannel,world.gameTime,generatorWanted)
    }
    override fun onBlockActivated(player: Player,side: Direction,vx: Float,vy: Float,vz: Float) =
        profile != null && Lockout.tryUse(this, coordonate(), player)
    override fun initialize() {
        if (ac != null) {
            bankTerminals?.onBreakBlock()
            bankTerminals=GhostPowerNode(coordonate(),front,Coordonate(0,1,0,0)) { side, edge ->
                if (cabinet.wallMounted) when {
                    side==front && edge==LRDU.Up -> ac.grid
                    side==front.left() && edge==LRDU.Down -> unit.solar
                    side==front.right() && edge==LRDU.Down -> ac.load
                    else -> null
                } else if (edge==LRDU.Down) when (side) {
                    front.left() -> ac.dc
                    front.right() -> ac.negative
                    else -> null
                } else null
            }.also { it.initialize() }
        }
        connect()
    }
    override fun onBreakElement() {
        super.onBreakElement()
        bankTerminals?.onBreakBlock()
        bankTerminals=null
    }
    override fun hasGui()=true
    override fun connectJob() {
        super.connectJob()
        ac?.controllers?.forEach(Eln.simulator.mna::addProcess)
        Eln.simulator.mna.addProcess(unit.controller)
    }
    override fun disconnectJob() {
        serverWorld()?.let { StandbyLink.remove(it,this) }
        Eln.simulator.mna.removeProcess(unit.controller)
        ac?.controllers?.forEach(Eln.simulator.mna::removeProcess)
        super.disconnectJob()
    }
    override fun onNeighborBlockChange() { super.onNeighborBlockChange();cabinet.checkWallSupport(this) }
    override fun getElectricalLoad(side: Direction,lrdu: LRDU): mods.eln.sim.ElectricalLoad? {
        if (ac != null) {
            if (cabinet.wallMounted && side == front) return when (lrdu) {
                LRDU.Down -> ac.dc
                LRDU.Up -> ac.negative
                else -> null
            }
            if (cabinet.wallMounted) return unit.negative.takeIf { side==front.left() && cabinet.acceptsCable(front,side,lrdu) }
        }
        if (!cabinet.acceptsCable(front,side,lrdu)) return null
        return when(side) {
        front.left() -> unit.solar
        (if(cabinet.wallMounted)Direction.YN else front.inverse) -> unit.negative
        front.right() -> ac?.load ?: unit.output
        (if(cabinet.wallMounted)Direction.YP else front) -> ac?.grid ?: if(unit.hybrid)unit.grid else null
        else -> null
        }
    }
    override fun getConnectionMask(side: Direction,lrdu: LRDU)=if(getElectricalLoad(side,lrdu)!=null)NodeBase.maskElectricalPower else 0
    override fun thermoMeterString(side: Direction): String?=thermal?.let { Utils.plotCelsius("Inverter: ",it.Tc) }
    override fun getThermalLoad(side: Direction,lrdu: LRDU)=thermal
    override fun readFromNBT(nbt: CompoundTag) {
        super.readFromNBT(nbt);unit.read(nbt);ac?.read(nbt)
        if (profile != null) lockout.readFromNBT(nbt)
        if (lockout.isLocked) lockoutChanged()
        generatorChannel=StandbyLink.channel(nbt.getStringOr("solarGeneratorChannel",""))
    }
    override fun writeToNBT(nbt: CompoundTag) {
        super.writeToNBT(nbt);unit.write(nbt);ac?.write(nbt)
        if (profile != null) lockout.writeToNBT(nbt)
        if (ac != null) nbt.putString("solarGeneratorChannel",generatorChannel)
    }
    // A dropped item can retain settings, but cannot copy stored electrical energy.
    override fun getItemStackNBT()=CompoundTag().also { unit.write(it);ac?.write(it);it.putDouble("solarJoules",0.0);it.putDouble("solarFedJoules",0.0) }
    override fun readItemStackNBT(nbt: CompoundTag?) { nbt?.copy()?.also { it.putDouble("solarJoules",0.0);it.putDouble("solarFedJoules",0.0);unit.read(it);ac?.read(it) } }
    override fun lockoutChanged() { if (lockout.isLocked) setRemoteClosed(false); needPublish() }
    override fun setRemoteClosed(closed: Boolean): Boolean {
        if (closed && (isBurnt || lockout.isLocked || !ac?.fault.isNullOrEmpty())) return false
        unit.enabled = closed
        ac?.let { it.enabled = closed; if (!closed) it.bypass.closed = false }
        if (!closed) serverWorld()?.let { StandbyLink.remove(it,this) }
        needPublish()
        return true
    }
    override fun telemetry(): DeviceTelemetry {
        val watts = ac?.outputWatts ?: unit.outputWatts
        val readings = linkedMapOf("voltage_v" to (ac?.load?.u ?: unit.output.u), "power_w" to watts,
            "pv_v" to (unit.solar.u-unit.negative.u), "pv_w" to unit.pvWatts, "dc_link_j" to unit.energy)
        if (ac != null) readings.putAll(mapOf("grid_w" to ac.gridWatts, "battery_v" to ac.batteryVolts, "export_w" to unit.feedWatts,
            "battery_charge_w" to connectedBanks.sumOf { (-it.terminalWatts).coerceAtLeast(0.0) },
            "battery_discharge_w" to connectedBanks.sumOf { it.terminalWatts.coerceAtLeast(0.0) },
            "generator_request" to if (generatorWanted) 1.0 else 0.0))
        thermal?.let { readings["temperature_c"] = it.Tc + PhysicalConstant.Tamb }
        return DeviceTelemetry(label.ifBlank { descriptor.name },readings,displayState().lowercase(java.util.Locale.ROOT),
            lockout.isLocked || isBurnt || !ac?.fault.isNullOrEmpty() || unit.status=="PROTECTED")
    }
    private fun displayState()=if(unit.feedWatts>1) "EXPORTING" else ac?.status ?: unit.displayStatus
    fun writeConfigTool(compound: CompoundTag,invoker: Player) {
        compound.putDouble("solarTarget",unit.target);compound.putBoolean("solarEnabled",unit.enabled);compound.putInt("solarPriority",unit.priority.ordinal);compound.putBoolean("solarGridFeed",unit.gridFeed)
    }
    fun readConfigTool(compound: CompoundTag,invoker: Player) {
        unit.setVoltage(compound.getDoubleOr("solarTarget",0.0));setRemoteClosed(compound.getBooleanOr("solarEnabled",false))
        unit.priority=SolarPriority.entries.getOrNull(compound.getIntOr("solarPriority",0)) ?: SolarPriority.SOLAR_FIRST;unit.gridFeed=compound.getBooleanOr("solarGridFeed",false);needPublish()
    }
    override fun networkUnserialize(stream: DataInputStream, player: ServerPlayer): Byte {
        if (profile != null && !DeviceControl.authorizedMenu(player, coordonate().pos(), ElnNodeMenu.TRANSPARENT)) return 0
        return networkUnserialize(stream)
    }
    override fun networkUnserialize(stream: DataInputStream): Byte {
        val id=super.networkUnserialize(stream)
        try {
            when(id.toInt()) {
                80 -> unit.setVoltage(stream.readDouble())
                81 -> setRemoteClosed(!unit.enabled)
                82 -> if (!lockout.isLocked) {
                    if (ac != null) {
                        ac.mode=IslandMode.entries[(ac.mode.ordinal+1)%IslandMode.entries.size]
                        ac.reset()
                    } else if(unit.hybrid)unit.priority=SolarPriority.entries[(unit.priority.ordinal+1)%SolarPriority.entries.size]
                }
                83 -> if(!unit.hybrid)unit.gridFeed=!unit.gridFeed
                84 -> if (ac != null && !lockout.isLocked) {
                    serverWorld()?.let { StandbyLink.remove(it,this) }
                    generatorChannel=StandbyLink.channel(stream.readUTF())
                }
                85 -> if (!lockout.isLocked) ac?.reset()
            }
        } catch(_: IOException) {}
        needPublish();return id
    }
    override fun networkSerialize(stream: DataOutputStream) {
        super.networkSerialize(stream)
        SolarDisplay().apply {
            target=unit.target;enabled=unit.enabled;priority=unit.priority.ordinal;status=unit.displayStatus
            pv=unit.solar.u-unit.negative.u;pvWatts=unit.pvWatts;grid=unit.grid.u;gridWatts=unit.gridWatts
            output=unit.output.u;watts=unit.outputWatts;energy=unit.energy;gridFeed=unit.gridFeed;feedWatts=unit.feedWatts;fedJoules=unit.fedJoules
            if (ac != null) {
                target=ac.target;priority=ac.mode.ordinal;status=displayState();grid=ac.grid.u;gridWatts=ac.gridWatts
                output=ac.load.u;watts=ac.outputWatts;batteryVolts=ac.batteryVolts;channel=generatorChannel
            }
            connections=node!!.lrduCubeMask.getTranslate(cabinet.connectionPlane(front))
        }.write(stream)
    }
    private val exporting get()=unit.gridFeed || unit.feedWatts>1
    private val measuredGridWatts get()=if(exporting)unit.feedWatts else ac?.gridWatts ?: unit.gridWatts
    private val measuredOutputVolts get()=ac?.load?.u ?: unit.output.u
    override fun multiMeterString(side: Direction): String {
        val volts=measuredOutputVolts
        val current=ac?.let { if (volts>1e-6) it.outputWatts/volts else 0.0 } ?: unit.outputSource.current
        return tr("Solar: %1$; grid: %2$; output: %3$",Utils.plotPower("",unit.pvWatts),
            Utils.plotPower("",measuredGridWatts),Utils.plotUIP(volts,current))
    }
    override fun getWaila()=linkedMapOf(
        tr("Solar power") to Utils.plotPower("",unit.pvWatts),
        (if(exporting)tr("Grid feed") else tr("Grid power")) to Utils.plotPower("",measuredGridWatts),
        tr("Output voltage") to Utils.plotVolt("",measuredOutputVolts),
        tr("Operating state") to solarStatus(displayState())
    ).apply { ac?.let { put(tr("Battery voltage"),Utils.plotVolt("",it.batteryVolts)) } }
}
