package mods.eln.transparentnode.renewable

import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.sim.IProcess
import mods.eln.sim.mna.SubSystem
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.sim.power.*
import net.minecraft.nbt.CompoundTag
import kotlin.math.*

enum class SolarPriority { SOLAR_FIRST, GRID_FIRST, SOLAR_ONLY, GRID_ONLY }

/** Perturb-and-observe matching of the panel's input impedance. Updates only on physical steps.
 * A conductance load has a unique operating point even across the panel's I-V knee; it does
 * not impose the negative input resistance of a constant-power load on a weak solar string.
 */
class MpptTracker {
    var resistance=100.0
        private set
    private var previousPower=Double.NaN
    private var direction=-1
    private var elapsed=0.0
    fun observe(seconds: Double,watts: Double,unrestricted: Boolean) {
        if(!unrestricted || !watts.isFinite() || watts<.01) { previousPower=Double.NaN;elapsed=0.0;return }
        elapsed+=seconds
        if(elapsed<.25)return
        elapsed=0.0
        // A current/power-limited upstream controller has a flat P-V plateau.
        // Do not keep reducing impedance across that plateau until its bus collapses.
        if(previousPower.isFinite() && watts<=previousPower*(1+1e-5))direction=-direction
        previousPower=watts
        resistance=(resistance*exp(direction*.035)).coerceIn(.0001,1e10)
    }
    fun read(tag: CompoundTag) {
        resistance=tag.getDoubleOr("mpptResistance",0.0).takeIf { it.isFinite() && it in .0001..1e10 } ?: 100.0
        previousPower=Double.NaN;elapsed=0.0
    }
    fun write(tag: CompoundTag) { tag.putDouble("mpptResistance",resistance) }
}

/** A small, explicitly energy-accounted DC-link reservoir decouples solar matching from the
 * regulated output. It starts EMPTY, stores joules in NBT, and cannot supply unpaid power.
 * It is not a battery bank: 5000 J is only a quarter-second at the hybrid's full rating.
 */
class SolarPowerUnit @JvmOverloads constructor(
    private val loads: MutableList<mods.eln.sim.mna.state.State>,
    private val components: MutableList<mods.eln.sim.mna.component.Component>,
    private val processes: MutableList<IProcess>,
    val hybrid: Boolean, val batteryCharging: Boolean=false, private val profile: ApsInverter? = null,
    private val exportBus: NbtElectricalLoad? = null
) {
    constructor(owner: TransparentNodeElement, hybrid: Boolean, batteryCharging: Boolean=false, profile: ApsInverter? = null,
                exportBus: NbtElectricalLoad? = null) :
        this(owner.electricalLoadList, owner.electricalComponentList, owner.electricalProcessList, hybrid, batteryCharging, profile, exportBus)
    companion object {
        const val CAPACITY=5000.0
        const val MAX_INPUT=51_200.0
        const val MAX_AMPS=200.0
        const val CHARGE_EFFICIENCY=.98
        const val OUTPUT_EFFICIENCY=.97
    }
    val rating get()=profile?.rating ?: if(hybrid)20_000.0 else 10_000.0
    private val pvAmps get() = profile?.pvAmps ?: MAX_AMPS
    private val outputAmps get() = profile?.let { if (batteryCharging) it.maxBatteryAmps else it.outputAmps } ?: MAX_AMPS
    val solar=NbtElectricalLoad("solarPositive")
    val negative=NbtElectricalLoad("solarNegative")
    val grid=NbtElectricalLoad("solarGrid")
    val output=NbtElectricalLoad("solarOutput")
    val batteryReturn=NbtElectricalLoad("solarBatteryReturn")
    private val gridPin=NbtElectricalLoad("solarGridPin")
    private val outputPin=NbtElectricalLoad("solarOutputPin")
    val inputSource=SwitchableVoltageSource("hybridGrid").apply { connectTo(gridPin,null) }
    val outputSource=SwitchableVoltageSource("hybridOutput").apply { connectTo(outputPin,if(batteryCharging)batteryReturn else null) }
    private val exportPin=exportBus?.let { NbtElectricalLoad("solarExportPin").apply { rs=.000001 } }
    private val exportSource=exportPin?.let { SwitchableVoltageSource("solarExport").apply { connectTo(it,null) } }
    private val exportWire=exportPin?.let { Resistor(it,exportBus).setR(.001) }
    var exportRequested=false
    private val gridWire=Resistor(grid,gridPin).apply { r=.005 }
    private val outputWire = Resistor(outputPin, output).apply {
        // The 400 V DC stage shares the battery rail with the charger and island inverter.
        // Its series impedance keeps those controlled sources from fighting a stiff PV output.
        r = if (batteryCharging && profile?.batteryVoltage == 400.0) .1 else .001
    }
    val harvest=Resistor(solar,negative)
    val tracker=MpptTracker()
    var energy=0.0
        private set
    var enabled=true
    var priority=SolarPriority.SOLAR_FIRST
    /** Optional grid-following output. Existing installations retain voltage-regulated mode. */
    var gridFeed=profile?.gridTie == true
        set(value) { field=profile?.gridTie ?: (value && !hybrid && !batteryCharging);gridReadySeconds=0.0;open("IDLE") }
    var fedJoules=0.0
        private set
    private val defaultTarget get() = profile?.let { if (batteryCharging) it.batteryChargeVolts else it.voltage }
        ?: if(batteryCharging)56.8 else 120.0
    var target=defaultTarget
        private set
    private var gridReadySeconds=0.0
    private var gridSeen=false
    private var dt=.05
    private var harvestCap=0.0
    private var solarBudget=0.0
    private var solarUsed=0.0
    private var gridCommand=0.0
    private var outputCommand=0.0
    private var powerRoundoff=0.0
    var pvWatts=0.0
        private set
    var heatWatts=0.0
        private set
    var status="IDLE"
        private set
    var diagnostic=""
        private set
    val gridWatts get()=max(0.0,-inputSource.p)
    val outputWatts get()=outputSource.p.coerceAtLeast(0.0)
    val feedWatts get()=when {
        gridFeed && outputSource.enabled -> max(0.0,output.u*outputSource.current)
        exportSource?.enabled==true -> max(0.0,requireNotNull(exportBus).u*exportSource.current)
        else -> 0.0
    }
    val displayStatus get()=when {
        !enabled->"DISABLED"
        status=="SOLAR" && outputWatts<1 && energy>CAPACITY*.99->"CURTAILED"
        status=="NO_POWER" && pvWatts>1->"CHARGING"
        status=="SOLAR" && outputWatts<1->"READY"
        else->status
    }
    private val solarAllowed get()=enabled && (!hybrid || priority!=SolarPriority.GRID_ONLY)
    private val gridAllowed get()=enabled && hybrid && priority!=SolarPriority.SOLAR_ONLY
    private val inputVoltageLimit get()=if(profile!=null)600.0 else if(batteryCharging)1000.0 else MAX_INPUT
    fun setVoltage(v: Double): Boolean {
        if(!v.isFinite() || if(profile!=null)v != defaultTarget else if(batteryCharging)v !in 52.0..58.4 else if(hybrid)v!=120.0 && v!=240.0 else v !in 12.0..3200.0)return false
        target=v;return true
    }
    val controller=object : ConservativePowerProcess {
        override fun beginStep(seconds: Double) {
            if(seconds.isFinite() && seconds>0)dt=seconds
            solarBudget=if(solarAllowed)min(rating,energy/dt*OUTPUT_EFFICIENCY) else 0.0
            harvestCap=if(solarAllowed)min(rating/(CHARGE_EFFICIENCY*OUTPUT_EFFICIENCY),(CAPACITY-energy)/dt/CHARGE_EFFICIENCY) else 0.0
        }
        override fun prepareStep() {
            if(enabled && !gridFeed && !outputSource.enabled && (profile == null || !batteryCharging && solarBudget > .00001)) {
                outputSource.u=target;outputSource.enabled=true
            }
        }
        private fun export(source: SwitchableVoltageSource, b: PortThevenin, nominal: Double, amps: Double) {
            if(!b.ohms.isFinite() || b.ohms<=0 || b.volts>=nominal*1.1) { open("GRID_VOLTAGE");return }
            if(solarBudget<=1e-8) { open("NO_POWER");return }
            val limit=if(profile!=null)minOf(solarBudget,rating*InverterGridControl.exportedFraction(b.volts,nominal)) else solarBudget
            if (limit <= 1e-8) { open("CURTAILED");return }
            val ceiling=if(profile!=null)InverterGridControl.outputCeiling(b.volts,nominal) else nominal*1.1
            val v=minOf((b.volts+hypot(b.volts,2*sqrt(limit)*sqrt(b.ohms)))/2,ceiling,b.volts+amps*b.ohms)
            solarUsed=(v*((v-b.volts)/b.ohms)).coerceIn(0.0,solarBudget)
            inputSource.enabled=false
            if(source!==outputSource)outputSource.enabled=false
            outputCommand=v;source.u=v;source.enabled=true
            powerRoundoff=portPowerResolution(v,b)
            status=if(solarUsed>1)"EXPORTING" else "GRID_READY"
        }
        override fun rootSystemPreStepProcess() {
            // Input resistance is a controlled electronic sink; its accepted energy is
            // transferred into the reservoir below, not also counted as resistor heat.
            val system=solar.subSystem
            val voltage=if(system!=null && system===negative.subSystem)system.solveVoltageDifferenceChecked(solar,negative)
                else Double.NaN
            harvest.r=if(harvestCap>.00001 && voltage.isFinite() && voltage in 6.0..inputVoltageLimit)
                maxOf(tracker.resistance,voltage/pvAmps,voltage*voltage/harvestCap,.0001) else 1e19
            if(!enabled) { open("DISABLED");return }
            val tie = exportSource
            if (tie != null && exportRequested && profile != null) {
                val bus=probePort(requireNotNull(exportPin),null,tie)
                gridSeen=bus.volts.isFinite() && InverterGridControl.gridVoltage(bus.volts,profile.voltage) && bus.ohms in 1e-12..1000.0
                if(gridSeen && gridReadySeconds>=InverterGridControl.RECONNECT_TIME) {
                    export(tie,bus,profile.voltage,profile.outputAmps)
                    return
                }
                diagnostic="Export reconnect at $gridReadySeconds s, grid ${bus.volts} V / ${bus.ohms} ohm"
            }
            tie?.enabled=false
            val b=probePort(outputPin,if(batteryCharging)batteryReturn else null,outputSource)
            if(gridFeed) {
                // Follow an already energized bus. Never bootstrap a dead output as a grid.
                // The probe excludes our own source, so the command is limited by external
                // bus impedance, available paid solar energy, current and voltage headroom.
                gridSeen = b.volts.isFinite() && InverterGridControl.gridVoltage(b.volts,target) && b.ohms in 1e-12..1000.0
                if(!b.volts.isFinite() || b.volts<target*.8 || b.ohms>=1e18 ||
                    profile != null && (!gridSeen || gridReadySeconds < InverterGridControl.RECONNECT_TIME)) { open("WAIT_GRID");return }
                export(outputSource,b,target,outputAmps)
                return
            }
            if(!b.volts.isFinite() || b.ohms.isNaN() || b.ohms<=0 || b.volts>=target) { open("BACKFEED");return }
            val a=if(gridAllowed)probePort(gridPin,null,inputSource) else PortThevenin(0.0,Double.POSITIVE_INFINITY)
            val gridCap=if(gridAllowed && a.volts.isFinite() && a.volts in 12.0..MAX_INPUT && a.ohms>=0 && a.ohms<1e18) {
                val current=if(a.ohms==0.0)MAX_AMPS else minOf(MAX_AMPS,a.volts/(2*a.ohms),max(0.0,(a.volts-6)/a.ohms))
                min(rating,current*(a.volts-a.ohms*current)*OUTPUT_EFFICIENCY)
            } else 0.0
            val cap=min(rating,solarBudget+gridCap)
            if(cap<=1e-8) { open("NO_POWER");return }
            val maxVoltage=if(b.ohms>=1e18)target else {
                val disc=hypot(b.volts,2*sqrt(cap)*sqrt(b.ohms))
                val powerVoltage=if(b.volts>=0)(b.volts+disc)/2 else 2*cap*b.ohms/(disc-b.volts)
                minOf(target,powerVoltage,b.volts+outputAmps*b.ohms).coerceAtLeast(0.0)
            }
            val watts=if(b.ohms>=1e18)0.0 else maxVoltage*((maxVoltage-b.volts)/b.ohms).coerceAtLeast(0.0)
            val solarFirst=!hybrid || priority!=SolarPriority.GRID_FIRST
            solarUsed=if(solarFirst)min(watts,solarBudget) else max(0.0,watts-gridCap)
            val gridOutput=(watts-solarUsed).coerceAtLeast(0.0)
            if(gridOutput>1e-9) {
                val power=gridOutput/OUTPUT_EFFICIENCY
                val amps=2*power/(a.volts+sqrt(max(0.0,a.volts*a.volts-4*a.ohms*power)))
                gridCommand=a.volts-a.ohms*amps;inputSource.u=gridCommand;inputSource.enabled=true
            } else inputSource.enabled=false
            outputCommand=maxVoltage;outputSource.u=maxVoltage;outputSource.enabled=true
            powerRoundoff=(if(inputSource.enabled)portPowerResolution(gridCommand,a)*OUTPUT_EFFICIENCY else 0.0)+
                portPowerResolution(outputCommand,b)
            status=if(maxVoltage<target*.999)"LIMITED" else if(gridOutput>1 && solarUsed>1)"ASSIST" else if(gridOutput>1)"GRID" else "SOLAR"
        }
        override fun acceptsCandidate(): Boolean {
            val system=solar.subSystem ?: run { diagnostic="no solar system";return false }
            val pv=system.pendingValue(solar)-(negative.subSystem?.pendingValue(negative) ?: return false)
            val amps=pv/harvest.r;val power=pv*amps
            if(!pv.isFinite() || power>harvestCap*(1+1e-6)+1e-5 || abs(amps)>pvAmps*1.000001) { diagnostic="PV $pv V, $power W, cap $harvestCap R ${harvest.r}";return false }
            val active=exportSource?.takeIf { it.enabled } ?: outputSource
            if(!active.enabled)return true
            val ampsLimit=if(active===exportSource)profile!!.outputAmps else outputAmps
            val pin=-pendingSourcePower(inputSource);val pout=pendingSourcePower(active)
            val ia=if(inputSource.enabled)inputSource.subSystem?.pendingValue(inputSource.currentState) ?: Double.NaN else 0.0
            val oa=-(active.subSystem?.pendingValue(active.currentState) ?: Double.NaN)
            val accepted=commandMatches(active.u,outputCommand) &&
                (!inputSource.enabled || commandMatches(inputSource.u,gridCommand)) &&
                ia in -1e-7..MAX_AMPS*1.000001 && oa in -1e-7..ampsLimit*1.000001 &&
                pout<=rating*1.000001 && solarUsed<=solarBudget+1e-6 && solarUsed>=0 &&
                balancedPower(pin+solarUsed/OUTPUT_EFFICIENCY,pout,OUTPUT_EFFICIENCY,powerRoundoff)
            if(!accepted)diagnostic="input $pin W / $ia A; output $pout W / $oa A; solar $solarUsed / $solarBudget W; commands ${inputSource.u} / $gridCommand, ${outputSource.u} / $outputCommand"
            return accepted
        }
        override fun failClosed() {
            harvest.r=1e19
            if (exportSource==null) gridSeen=false
            open("PROTECTED")
        }
        override fun isolatesLoadOnFailure()=true
        override fun connectedSystems(): Set<SubSystem> = setOfNotNull(solar.subSystem,negative.subSystem,gridPin.subSystem,outputPin.subSystem,
            if(batteryCharging)batteryReturn.subSystem else null,exportPin?.subSystem)
        override fun trialSources()=listOfNotNull(inputSource.takeIf { profile == null },outputSource,exportSource)
        override fun startupInputSources()=if(gridAllowed)listOf(inputSource) else emptyList()
        override fun startupOutputTargets()=if(enabled && !gridFeed && (profile == null || !batteryCharging && solarBudget > .00001))
            mapOf(outputSource to target) else emptyMap()
        override fun iterationRegion()=status
    }
    private fun open(reason: String) { inputSource.enabled=false;outputSource.enabled=false;exportSource?.enabled=false;solarUsed=0.0;status=reason }
    init {
        val pvPorts=listOf(solar,negative,output,outputPin)
        (if (profile == null) pvPorts+listOf(grid,gridPin) else pvPorts).forEach { it.rs=.000001;loads.add(it) }
        if(batteryCharging) { batteryReturn.rs=.000001;loads.add(batteryReturn);components.add(Resistor(batteryReturn,null).apply { r=1e6 }) }
        if(exportPin!=null) {
            loads.add(exportPin)
            components.addAll(listOfNotNull(exportSource,exportWire))
        }
        if(profile==null)components.addAll(listOf(inputSource,gridWire,Resistor(grid,null).pullDown()))
        components.addAll(listOf(outputSource,outputWire,harvest,
            // Reference the isolated PV return without a hard ground bond. A 1 Gohm
            // bleed is numerically indistinguishable from a floating island behind
            // low-resistance cable, and its discarded KCL row can reject the solve.
            Resistor(negative,null).apply { r=1e6 },Resistor(output,null).pullDown()))
        processes.add(IProcess(::account))
    }
    fun account(seconds: Double) {
        if(!seconds.isFinite() || seconds<=0)return
        gridReadySeconds=if(enabled && (gridFeed || exportRequested) && gridSeen)minOf(gridReadySeconds+seconds,InverterGridControl.RECONNECT_TIME) else 0.0
        val volts=solar.u-negative.u
        pvWatts=if(volts in 0.0..inputVoltageLimit)harvest.p.coerceAtLeast(0.0) else 0.0
        val discharge=if(outputSource.enabled || exportSource?.enabled==true)solarUsed/OUTPUT_EFFICIENCY else 0.0
        energy=(energy+(pvWatts*CHARGE_EFFICIENCY-discharge)*seconds).coerceIn(0.0,CAPACITY)
        heatWatts=pvWatts*(1-CHARGE_EFFICIENCY)+(discharge+gridWatts)*(1-OUTPUT_EFFICIENCY)+gridWire.p+outputWire.p+(exportWire?.p ?: 0.0)
        fedJoules=(fedJoules+feedWatts*seconds).coerceAtMost(1e18)
        tracker.observe(seconds,pvWatts,solarAllowed && harvest.r<=tracker.resistance*1.001)
    }
    fun read(tag: CompoundTag) {
        enabled=!tag.contains("solarEnabled") || tag.getBooleanOr("solarEnabled",false)
        priority=SolarPriority.entries.getOrNull(tag.getIntOr("solarPriority",0)) ?: SolarPriority.SOLAR_FIRST
        gridFeed=tag.getBooleanOr("solarGridFeed",false)
        fedJoules=tag.getDoubleOr("solarFedJoules",0.0).takeIf { it.isFinite() && it>=0 }?.coerceAtMost(1e18) ?: 0.0
        target=defaultTarget;setVoltage(tag.getDoubleOr("solarTarget",0.0))
        energy=tag.getDoubleOr("solarJoules",0.0).takeIf { it.isFinite() }?.coerceIn(0.0,CAPACITY) ?: 0.0
        tracker.read(tag);open("IDLE")
    }
    fun write(tag: CompoundTag) {
        tag.putBoolean("solarEnabled",enabled);tag.putInt("solarPriority",priority.ordinal);tag.putDouble("solarTarget",target)
        tag.putDouble("solarJoules",energy);tracker.write(tag)
        tag.putBoolean("solarGridFeed",gridFeed);tag.putDouble("solarFedJoules",fedJoules)
    }
}
