package mods.eln.transparentnode.standby

import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.nbt.NbtElectricalLoad
import net.minecraft.nbt.CompoundTag

class AtsUnit(
    private val loads: MutableList<mods.eln.sim.mna.state.State>,
    private val components: MutableList<mods.eln.sim.mna.component.Component>,
    private val processes: MutableList<IProcess>,
    private val contactChanged: (Boolean)->Unit = {}
) {
    constructor(owner: TransparentNodeElement, contactChanged: (Boolean)->Unit = {}) :
        this(owner.electricalLoadList,owner.electricalComponentList,owner.electricalProcessList,contactChanged)
    val mains=NbtElectricalLoad("atsMains").apply { rs=.000001 }
    val backup=NbtElectricalLoad("atsBackup").apply { rs=.000001 }
    val output=NbtElectricalLoad("atsOutput").apply { rs=.000001 }
    val mainContact=TransferContact(mains,output)
    val backupContact=TransferContact(backup,output)
    val control=TransferControl()
    var nominal=240.0
        private set
    var enabled=true
        private set
    var channel=""
    var locked = false
        private set
    val watts get()=(output.u*(mainContact.current+backupContact.current)).coerceAtLeast(0.0)
    val status get()=when {
        locked -> "LOCKED_OUT"
        !enabled || control.mode == TransferMode.OFF -> "OFF"
        control.selected==TransferFeed.MAINS -> "MAINS"
        control.selected==TransferFeed.GENERATOR -> "GENERATOR"
        control.backupFault -> "BACKUP_FEED_FAULT"
        control.request -> "WAITING_GENERATOR"
        else -> "TRANSFER"
    }
    init {
        loads.addAll(listOf(mains,backup,output))
        components.addAll(listOf(mainContact,backupContact))
        listOf(mains,backup,output).forEach { pin -> components.add(Resistor(pin,null).apply { r=1e10 }) }
        processes.add(IProcess(::tick))
    }
    fun resetLinkedGenerators(world: Any,tick: Long)=StandbyLink.resetGenerators(world,channel,tick).also {
        if(it.linked>0)control.resetBackupFault()
    }
    fun tick(seconds: Double) {
        val selected=control.step(seconds,mains.u,backup.u,nominal,enabled && !locked)
        contacts(selected==TransferFeed.MAINS,selected==TransferFeed.GENERATOR)
    }
    private fun contacts(main: Boolean, backup: Boolean, audible: Boolean=true) {
        val opened=mainContact.closed && !main || backupContact.closed && !backup
        val closed=!mainContact.closed && main || !backupContact.closed && backup
        // Open first; sound follows actual mechanical changes, never solver retries or GUI refreshes.
        if(!main)mainContact.closed=false
        if(!backup)backupContact.closed=false
        if(main)mainContact.closed=true
        if(backup)backupContact.closed=true
        if(audible) {
            if(opened)contactChanged(false)
            if(closed)contactChanged(true)
        }
    }
    @JvmOverloads fun reset(audible: Boolean=true) { contacts(false,false,audible);control.reset() }
    fun setVoltage(value: Double): Boolean {
        if(!TransferControl.validVoltage(value))return false
        nominal=value;reset();return true
    }
    fun setEnabled(value: Boolean) { enabled=value;reset() }
    fun setLocked(value: Boolean) { if (locked != value) { locked = value; reset() } }
    fun setMode(value: TransferMode) {
        if (control.mode == value) return
        reset()
        control.setMode(value)
    }
    fun configure(tolerance: Double, transferDelay: Double, retransferDelay: Double): Boolean {
        if (!control.configure(tolerance, transferDelay, retransferDelay)) return false
        reset()
        return true
    }
    fun read(nbt: CompoundTag) {
        reset(false);nominal=nbt.getDoubleOr("atsVoltage", 0.0).takeIf(TransferControl::validVoltage) ?: 240.0
        enabled=!nbt.contains("atsEnabled") || nbt.getBooleanOr("atsEnabled", false)
        channel=StandbyLink.channel(nbt.getStringOr("standbyChannel", ""))
        control.setMode(TransferMode.entries.getOrElse(nbt.getIntOr("atsMode", 0)) { TransferMode.AUTO })
        if (!control.configure(nbt.getDoubleOr("atsTolerance", .1), nbt.getDoubleOr("atsTransferDelay", 1.0),
            nbt.getDoubleOr("atsRetransferDelay", 5.0))) control.configure(.1, 1.0, 5.0)
    }
    fun write(nbt: CompoundTag) {
        nbt.putDouble("atsVoltage",nominal);nbt.putBoolean("atsEnabled",enabled);nbt.putString("standbyChannel",channel)
        nbt.putInt("atsMode", control.mode.ordinal)
        nbt.putDouble("atsTolerance", control.tolerance)
        nbt.putDouble("atsTransferDelay", control.transferDelay)
        nbt.putDouble("atsRetransferDelay", control.retransferDelay)
    }
}
