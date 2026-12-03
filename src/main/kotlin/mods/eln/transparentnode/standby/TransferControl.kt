package mods.eln.transparentnode.standby

import mods.eln.sim.mna.SubSystem
import mods.eln.sim.mna.component.Bipole
import mods.eln.sim.mna.state.State

/** A genuinely open contact has no conductance and reports no current. */
class TransferContact(a: State,b: State) : Bipole(a,b) {
    var closed=false
        set(value) { if(field!=value) { field=value;dirty() } }
    val resistance=.002
    val power get()=u*current
    override fun applyTo(system: SubSystem) {
        if(!closed)return
        val conductance=1/resistance
        system.addToA(aPin,aPin,conductance);system.addToA(aPin,bPin,-conductance)
        system.addToA(bPin,bPin,conductance);system.addToA(bPin,aPin,-conductance)
    }
    override fun getCurrent()=if(closed)u/resistance else 0.0
}

enum class TransferFeed { OPEN, MAINS, GENERATOR }

/** Operating modes adapted from the donor TransferSwitchLogic. */
enum class TransferMode { AUTO, MAINS, BACKUP, OFF }

/** Physical-time debounce and break-before-make; no timers run during solver retries. */
class TransferControl {
    var selected=TransferFeed.OPEN
        private set
    var request=false
        private set
    var backupFault=false
        private set
    var mode = TransferMode.AUTO
        private set
    var tolerance = .1
        private set
    var transferDelay = 1.0
        private set
    var retransferDelay = 5.0
        private set
    private var pending=TransferFeed.OPEN
    private var breakTime=0.0
    private var failed=0.0
    private var recovered=0.0
    private var backupStable=0.0
    private var backupStopped=0.0
    fun reset() { selected=TransferFeed.OPEN;pending=TransferFeed.OPEN;request=false;backupFault=false;breakTime=0.0;failed=0.0;recovered=0.0;backupStable=0.0;backupStopped=0.0 }
    fun setMode(value: TransferMode) {
        if (mode == value) return
        mode = value
        reset()
    }

    fun configure(window: Double, failDelay: Double, recoverDelay: Double): Boolean {
        if (window !in .05..0.20 || failDelay !in .25..30.0 || recoverDelay !in .25..120.0) return false
        tolerance = window
        transferDelay = failDelay
        retransferDelay = recoverDelay
        return true
    }

    fun resetBackupFault() { if(backupFault) { backupFault=false;backupStable=0.0;backupStopped=0.0 } }
    fun step(seconds: Double,mains: Double,backup: Double,nominal: Double,enabled: Boolean=true): TransferFeed {
        if(!seconds.isFinite() || seconds<=0)return selected
        if(!enabled || mode == TransferMode.OFF || !validVoltage(nominal)) { reset();return selected }
        fun valid(volts: Double, window: Double) = volts.isFinite() && volts / nominal in (1.0 - window)..(1.0 + window)
        val mainGood = valid(mains, tolerance * if (selected == TransferFeed.MAINS) 2.0 else 1.0)
        val backupGood = valid(backup, tolerance * 1.5)
        if(selected==TransferFeed.GENERATOR && !backupGood)backupFault=true
        backupStopped=if(backup.isFinite() && backup<nominal*.1)backupStopped+seconds else 0.0
        if(backupStopped>=1.0)backupFault=false
        failed=if(mainGood)0.0 else failed+seconds
        recovered=if(mainGood)recovered+seconds else 0.0
        backupStable=if(backupGood)backupStable+seconds else 0.0
        when (mode) {
            TransferMode.AUTO -> {
                if (failed >= transferDelay) request = true
                if (recovered >= retransferDelay) { request = false; backupFault = false }
            }
            TransferMode.MAINS -> request = false
            TransferMode.BACKUP -> request = true
            TransferMode.OFF -> return TransferFeed.OPEN
        }
        val desired = when {
            mainGood && !request -> TransferFeed.MAINS
            request && backupStable >= 1.0 && !backupFault -> TransferFeed.GENERATOR
            else -> TransferFeed.OPEN
        }
        if(selected!=TransferFeed.OPEN && selected!=desired)selected=TransferFeed.OPEN
        if(desired!=pending) { pending=desired;breakTime=0.0;return selected }
        if(selected==TransferFeed.OPEN) {
            breakTime+=seconds
            if(breakTime>=.25)selected=pending
        }
        return selected
    }
    companion object { fun validVoltage(v: Double)=v.isFinite() && v in 12.0..51_200.0 }
}
