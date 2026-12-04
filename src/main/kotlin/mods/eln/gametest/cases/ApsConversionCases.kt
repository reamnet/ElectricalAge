package mods.eln.gametest.cases

import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.misc.LRDU
import mods.eln.sim.ElectricalConnection
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Bipole
import mods.eln.sim.mna.component.Component
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.VoltageSource
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.AdvancedStorage
import mods.eln.transparentnode.battery.BatteryFamily
import mods.eln.transparentnode.renewable.ApsInverter
import mods.eln.transparentnode.renewable.SolarElement
import mods.eln.transparentnode.renewable.StringCombinerElement
import mods.eln.transparentnode.offgrid.IslandMode
import mods.eln.transparentnode.converter.VariableDcDcElement
import mods.eln.sixnode.electricalcable.UtilityCables
import mods.eln.sixnode.electricalcable.UtilityCableMaterial
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.transparentnode.standby.AtsElement
import mods.eln.transparentnode.standby.GeneratorTier
import mods.eln.transparentnode.standby.StandbyGeneratorElement
import mods.eln.transparentnode.standby.StandbyTank
import mods.eln.transparentnode.windturbine.WindTurbineElement
import mods.eln.transparentnode.solarpanel.SolarPanelElement
import kotlin.math.abs

object ApsConversionCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(
        GridTie(ApsInverter.GRID_TIE_230), GridTie(ApsInverter.GRID_TIE_400), GridTie(ApsInverter.CENTRAL),
        Standalone(), Hybrid(ApsInverter.HYBRID_230), Hybrid(ApsInverter.HYBRID_400), HybridExport(),
        Combiner(false), Combiner(true), Microgrid(), SolarBank()
    )

    private abstract class Circuit : TestCase {
        override fun width() = 24
        override fun height() = 12
        override fun depth() = 24
        override fun floorDepth() = depth()
        private val parts = mutableListOf<Component>()
        private val loads = mutableListOf<ElectricalLoad>()
        protected fun <T : Component> add(part: T): T = part.also { parts.add(it); Eln.simulator.addElectricalComponent(it) }
        protected fun supply(name: String, volts: Double, target: ElectricalLoad, resistance: Double): VoltageSource {
            val pin = ElectricalLoad().apply { rs = .001 }
            loads.add(pin)
            Eln.simulator.addElectricalLoad(pin)
            add(Resistor(pin,target).setR(resistance))
            return add(VoltageSource(name,pin,null).setU(volts))
        }
        protected fun panel(c: TestContext, inverter: SolarElement, name: String = "2x3 Solar Panel"): SolarPanelElement {
            val server = c.level().server
            server.commands.performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),"time set noon")
            server.setWeatherParameters(100000,0,false,false)
            val panel = c.placeTransparent(Ids.transparent(name),c.at(5,1,12)) as SolarPanelElement
            add(Resistor(TestContext.field(panel,"positiveLoad"),inverter.unit.solar).setR(.025))
            add(Resistor(TestContext.field(panel,"negativeLoad"),inverter.unit.negative).setR(.025))
            return panel
        }
        protected fun enclosedBank(c: TestContext, inverter: SolarElement, bankId: Int): AdvancedBatteryElement {
            val posts = inverter.coordonate().pos().above()
            val along = inverter.front.toEnumFacing()
            val batteryAt = posts.relative(along, 5)
            c.floor(batteryAt.below())
            val bank = c.placeTransparent(bankId, batteryAt) as AdvancedBatteryElement
            for (side in listOf(inverter.front.left(), inverter.front.right())) {
                for (distance in 0..5) {
                    val ductAt = posts.relative(side.toEnumFacing()).relative(along, distance)
                    c.placeTransparent(mods.eln.utility.modular.Busbars.ENCLOSED_ID, ductAt)
                }
            }
            c.check("enclosed ducts connect both hybrid posts to the elevated managed bank",
                c.nodeAt(posts).nodeConnectionList.size == 2 && bank.node.nodeConnectionList.size == 2, "")
            return bank
        }
        protected fun cleanup() {
            for (part in parts.asReversed()) {
                Eln.simulator.removeElectricalComponent(part)
                if (part is Bipole) part.breakConnection()
            }
            for (load in loads) Eln.simulator.removeElectricalLoad(load)
        }
    }

    private class Microgrid : Circuit() {
        override fun id() = "aps04_conversion_microgrid"
        override fun ticks() = 810
        private lateinit var ats: AtsElement
        private lateinit var diesel: StandbyGeneratorElement
        private lateinit var hybrid: SolarElement
        private lateinit var bank: AdvancedBatteryElement
        private lateinit var load: Resistor
        private lateinit var wind: WindTurbineElement
        private lateinit var boost: VariableDcDcElement
        private val weather = IProcess { wind.pmg.setWind(15.0) }

        override fun build(c: TestContext) {
            ats = c.placeTransparent((124 shl 6)+6,c.at(9,1,5)) as AtsElement
            diesel = c.placeTransparent(GeneratorTier.DIESEL_SMALL.lookup,c.at(15,1,5)) as StandbyGeneratorElement
            hybrid = c.placeTransparent(ApsInverter.HYBRID_230.lookup,c.at(10,1,12)) as SolarElement
            bank = c.placeTransparent(AdvancedStorage.batteryId(BatteryFamily.LIFEPO4),c.at(17,1,12)) as AdvancedBatteryElement
            wind = c.placeTransparent(3140,c.at(4,1,17)) as WindTurbineElement
            boost = c.placeTransparent(134,c.at(9,1,18)) as VariableDcDcElement
            val relay = c.placeSix(5120,c.at(12,1,16)) as OvercurrentRelayElement
            panel(c,hybrid)
            val wire = UtilityCables.all.first {
                it.sizeLabel=="8 AWG" && it.material==UtilityCableMaterial.COPPER && it.insulationVoltageRating==600.0 && it.insulated
            }
            for (i in 0..1) boost.inventory.setItem(i,wire.newItemStack().also { wire.setRemainingLengthMeters(it,6.0) })
            boost.inventory.setItem(2,Eln.findItemStack("Optimal Ferromagnetic Core",1))
            boost.inventory.setChanged()
            boost.settings.mode="VOLTAGE"
            boost.settings.value=230.0
            val ac=requireNotNull(hybrid.ac)
            ac.setChargeAmps(0.0)
            hybrid.unit.enabled=false
            val spool=wire.newItemStack().also { wire.setRemainingLengthMeters(it,6.0) }
            val mast=wind.coordonate().pos().west()
            val result=mods.eln.node.voxel.AwgCablePart.place(c.level(),mast,0,8,16,8,spool)
            c.check("wind feeder paid for native AWG", result==null && wire.getRemainingLengthMeters(spool)==5.0,"$result")
            var cable: ElectricalLoad? = null
            requireNotNull(c.voxelAt(mast)).liveLinksForDiff { link ->
                if (link[3]=="AWG run") cable=link[1] as ElectricalLoad
            }
            val windFeeder=add(Resistor(requireNotNull(cable),bank.plus).setR(.15))
            add(Resistor(bank.minus,null).setR(.01))
            Eln.simulator.addSlowPreProcess(weather)
            add(ElectricalConnection(ac.dc,bank.plus))
            add(ElectricalConnection(ac.negative,bank.minus))
            add(Resistor(ats.unit.output,ac.grid).setR(.02))
            add(Resistor(diesel.unit.output,boost.primary).setR(.02))
            add(Resistor(boost.secondary,ats.unit.backup).setR(.02))
            add(Resistor(ac.load,relay.supply).setR(.02))
            load=add(Resistor(relay.output,null).setR(230.0*230.0/320.0))
            relay.setRemoteClosed(true)
            ats.unit.setVoltage(230.0)
            ats.unit.channel=id()
            diesel.unit.channel=id()
            (diesel.unit.fuel as StandbyTank).tank.fill(
                net.neoforged.neoforge.fluids.FluidStack(mods.eln.oil.Oil.Cut.DIESEL.source.get(),3000),true)
            bank.bank.transfer(.40*bank.bank.capacity)
            val utility=supply("microgrid utility",230.0,ats.unit.mains,.03)
            c.after(190) {
                c.check("wind supplies the managed DC bus through its paid AWG feeder",
                    wind.pmg.electricalPower>20 && windFeeder.current>0.3 &&
                        -bank.terminalWatts in 10.0..wind.pmg.electricalPower,
                    "wind=${wind.pmg.electricalPower} feed=${windFeeder.current} bank=${bank.terminalWatts} BMS=${bank.fault}")
                wind.setRemoteClosed(false)
                hybrid.unit.enabled=true
            }
            c.after(260) {
                c.check("utility and renewable sources energize the protected microgrid",
                    ac.bypass.closed && ats.unit.mainContact.closed && load.p>280 &&
                        hybrid.unit.pvWatts>100,
                    "load=${load.p} PV=${hybrid.unit.pvWatts}")
                utility.u=0.0
            }
            c.after(322) {
                c.check("after utility loss the inverter backs up the protected load from DC",
                    !ats.unit.mainContact.closed && !ac.bypass.closed && load.p>280 && ac.outputWatts>300,
                    "inverter=${ac.status} load=${load.p} ATS=${ats.unit.status} BMS=${bank.fault} PV=${hybrid.unit.status}")
            }
            c.after(530) {
                c.check("diesel backup starts, feeds the ATS and resumes hybrid grid mode",
                    diesel.unit.running && ats.unit.backupContact.closed && !ats.unit.mainContact.closed && ac.bypass.closed && load.p>280,
                    "diesel=${diesel.unit.status} ATS=${ats.unit.status} inverter=${ac.status} load=${load.p}")
                utility.u=230.0
            }
        }

        override fun measure(c: TestContext) {
            try {
                c.check("microgrid returns to utility and stops the diesel",
                    ats.unit.mainContact.closed && !ats.unit.backupContact.closed && !diesel.unit.running && load.p>280,
                    "ATS=${ats.unit.status} diesel=${diesel.unit.status} load=${load.p}")
            } finally {
                Eln.simulator.removeSlowPreProcess(weather)
                cleanup()
            }
        }
    }

    private class HybridExport : Circuit() {
        override fun id()="aps04_conversion_hybrid_live_grid_export"
        override fun ticks()=345
        private lateinit var inverter: SolarElement
        private var exported=0.0
        private var most=0.0
        private val meter=IProcess { dt ->
            exported+=inverter.unit.feedWatts*dt
            most=maxOf(most,inverter.unit.feedWatts)
        }
        override fun build(c: TestContext) {
            inverter=c.placeTransparent(ApsInverter.HYBRID_230.lookup,c.at(10,1,12)) as SolarElement
            val ac=requireNotNull(inverter.ac)
            ac.mode=IslandMode.EXPORT
            panel(c,inverter)
            val grid=supply("utility export receiver",230.0,ac.grid,.30)
            Eln.simulator.addElectricalProcess(meter)
            c.after(278) {
                c.check("hybrid exports actual PV work without a battery demand",
                    exported > 750 && most > 100 && ac.chargeWatts < .001,
                    "${inverter.telemetry()} exported=$exported J peak=$most W solar=${inverter.unit.status} ${inverter.unit.diagnostic} grid=${grid.p}")
                grid.u=0.0
            }
        }
        override fun measure(c: TestContext) {
            try {
                val ac=requireNotNull(inverter.ac)
                c.check("hybrid export stops after utility loss instead of energizing mains",
                    inverter.unit.feedWatts < .001 && abs(ac.grid.u) < .001 && !ac.bypass.closed,
                    inverter.telemetry().toString())
            } finally { Eln.simulator.removeElectricalProcess(meter); cleanup() }
        }
    }

    // The donor central inverter case exercises live grid feed, voltage-watt curtailment and operator isolation.
    private class GridTie(val tier: ApsInverter) : Circuit() {
        override fun id() = "aps04_conversion_" + tier.name.lowercase()
        override fun ticks() = 290
        private lateinit var inverter: SolarElement
        private lateinit var grid: VoltageSource
        private var produced = 0.0
        private var harvested = 0.0
        private val meter = IProcess { dt ->
            produced += inverter.unit.feedWatts*dt
            harvested += inverter.unit.pvWatts*dt
        }
        override fun build(c: TestContext) {
            inverter = c.placeTransparent(tier.lookup,c.at(10,1,12)) as SolarElement
            panel(c,inverter)
            grid = supply("grid reference",0.0,inverter.unit.output,.30)
            Eln.simulator.addElectricalProcess(meter)
            c.after(38) {
                c.check("grid following does not energize a dead circuit", inverter.unit.feedWatts < .001, inverter.unit.status)
                grid.u = tier.voltage
            }
            c.after(205) {
                c.check("live grid accepts paid PV work within the inverter rating", inverter.unit.feedWatts in 50.0..tier.rating &&
                    grid.p < -45 && ScadaDevices.contacts(inverter).single().closed,
                    "${inverter.telemetry()} grid=${grid.p}")
                grid.u = tier.voltage*1.085
            }
            c.after(230) {
                c.check("donor voltage-watt curve curtails injection", inverter.unit.feedWatts < .01, inverter.unit.status)
                grid.u = tier.voltage
                inverter.setRemoteClosed(false)
            }
        }
        override fun measure(c: TestContext) {
            try {
                c.check("accepted output stays within the PV work budget and operator isolation persists",
                    produced > 100 && produced < harvested*.98*.97 && inverter.unit.feedWatts < .001 &&
                        !ScadaDevices.contacts(inverter).single().closed,
                    "exported=$produced J PV=$harvested J")
            } finally {
                Eln.simulator.removeElectricalProcess(meter)
                cleanup()
            }
        }
    }

    private class Standalone : Circuit() {
        override fun id() = "aps04_conversion_off_grid_from_solar"
        override fun ticks() = 180
        private lateinit var inverter: SolarElement
        private lateinit var load: Resistor
        override fun build(c: TestContext) {
            inverter=c.placeTransparent(ApsInverter.OFF_GRID_230.lookup,c.at(10,1,12)) as SolarElement
            panel(c,inverter)
            load=add(Resistor(inverter.unit.output,null).setR(120.0))
        }
        override fun measure(c: TestContext) {
            try {
                c.check("island regulator drives its own 230 V load from PV",
                    load.p > 200 && inverter.unit.output.u in 200.0..230.01 && inverter.unit.pvWatts > 250 &&
                        inverter.unit.outputWatts >= load.p,
                    inverter.telemetry().toString())
            } finally { cleanup() }
        }
    }

    private class Hybrid(val tier: ApsInverter) : Circuit() {
        override fun id()="aps04_conversion_" + tier.name.lowercase() + "_managed_transfer"
        override fun ticks()=465
        private lateinit var inverter: SolarElement
        private lateinit var bank: AdvancedBatteryElement
        private lateinit var load: Resistor
        private var stored=0.0
        private var beforeOutage=0.0
        override fun build(c: TestContext) {
            inverter=c.placeTransparent(tier.lookup,c.at(10,1,12)) as SolarElement
            val ac = requireNotNull(inverter.ac)
            val bankId=if(tier.batteryVoltage==400.0) AdvancedStorage.containerId(BatteryFamily.LIFEPO4)
                else AdvancedStorage.batteryId(BatteryFamily.LIFEPO4)
            if (tier == ApsInverter.HYBRID_400) {
                bank = enclosedBank(c, inverter, bankId)
            } else {
                bank = c.placeTransparent(bankId, c.at(17, 1, 12)) as AdvancedBatteryElement
                add(ElectricalConnection(ac.dc, bank.plus))
                add(ElectricalConnection(ac.negative, bank.minus))
            }
            val grid=supply("utility",tier.voltage,ac.grid,.06)
            load=add(Resistor(ac.load,null).setR(tier.voltage*tier.voltage/320.0))
            bank.bank.transfer(bank.bank.capacity*.4)
            stored=bank.bank.energy
            c.after(108) { stored=bank.bank.energy }
            c.after(155) {
                c.check("grid bypass and isolated charger serve the installation",
                    ac.bypass.closed && bank.bank.energy > stored && ac.chargeWatts > 100 && load.p > 280,
                    "${inverter.telemetry()} load=${load.p} stored=${bank.bank.energy-stored} bank=${bank.fault} charger=${ac.charger.status}")
                beforeOutage=bank.bank.energy
                grid.u=0.0
            }
            c.after(260) {
                c.check("utility loss transfers to the native battery without backfeed",
                    !ac.bypass.closed && abs(ac.grid.u) < .01 && load.p > 280 &&
                        bank.bank.energy < beforeOutage && -ac.inverterInput.p > ac.outputWatts,
                    "${inverter.telemetry()} load=${load.p} bank=${bank.bank.energy-beforeOutage} fault=${bank.fault} supply=${ac.supply.status} solar=${inverter.unit.diagnostic}")
                val outputKey=mods.eln.i18n.I18N.tr("Output voltage")
                c.check("the field diagnostic reports the live load terminals",
                    inverter.getWaila()[outputKey]==mods.eln.misc.Utils.plotVolt("",ac.load.u),inverter.getWaila().toString())
                grid.u=tier.voltage
            }
        }
        override fun measure(c: TestContext) {
            try {
                val ac=requireNotNull(inverter.ac)
                c.check("stable utility returns after the break-before-make delay",
                    ac.bypass.closed && !ac.inverterOutput.enabled && load.p > 280, inverter.telemetry().toString())
            } finally { cleanup() }
        }
    }

    private class SolarBank : Circuit() {
        override fun id() = "aps05_hybrid_400_solar_and_bank_under_load"
        override fun ticks() = 450
        private lateinit var inverter: SolarElement
        private lateinit var bank: AdvancedBatteryElement
        private lateinit var load: Resistor
        private var before = 0.0

        override fun build(c: TestContext) {
            inverter = c.placeTransparent(ApsInverter.HYBRID_400.lookup, c.at(10, 1, 12)) as SolarElement
            bank = enclosedBank(c, inverter, AdvancedStorage.containerId(BatteryFamily.LIFEPO4))
            bank.bank.transfer(bank.bank.profile.energyAt(.15))
            before = bank.bank.energy
            panel(c, inverter, "Small Solar Panel")
            load = add(Resistor(requireNotNull(inverter.ac).load, null).setR(400.0 * 400 / 110))
            c.after(225) {
                c.check("limited PV and the managed bank share a 110 W load without a voltage fault",
                    bank.fault.isEmpty() && bank.bank.energy < before && load.p > 100,
                    "${inverter.telemetry()} ${bank.readings()} delta=${bank.bank.energy - before} load=${load.p}")
                before = bank.bank.energy
                load.r = 400.0 * 400 / 30
            }
        }

        override fun measure(c: TestContext) {
            try {
                c.check("loaded hybrid stores its surplus PV energy without tripping the bank",
                    bank.fault.isEmpty() && bank.bank.energy > before + 50 && load.p in 29.0..31.0,
                    "${inverter.telemetry()} ${bank.readings()} delta=${bank.bank.energy - before} load=${load.p}")
            } finally { cleanup() }
        }
    }

    private class Combiner(private val wide: Boolean) : Circuit() {
        override fun id()="aps04_conversion_combiner_" + if (wide) "four_inputs" else "reverse_trip"
        override fun ticks()=115
        private lateinit var combiner: StringCombinerElement
        private lateinit var load: Resistor
        override fun build(c: TestContext) {
            combiner=c.placeTransparent((73 shl 6)+if (wide) 6 else 5,c.at(12,1,12)) as StringCombinerElement
            for ((i,pin) in combiner.inLoads.withIndex()) supply("string $i",if (i==0) 100.0 else 106.0,pin,1.0)
            load=add(Resistor(combiner.outLoad,null).setR(55.0))
            if (wide) {
                val ghost=combiner.coordonate().pos().relative(combiner.front.right().toEnumFacing())
                val node=Eln.nodeManager.getNodeFromCoordonate(mods.eln.misc.Coordonate(ghost,c.level()))
                c.check("recombiner ghost has two distinct native ports",node?.getElectricalLoad(combiner.front.inverse,LRDU.Down)===combiner.inLoads[2] &&
                    node.getElectricalLoad(combiner.front.right(),LRDU.Down)===combiner.inLoads[3],"node=$node")
            }
        }
        override fun measure(c: TestContext) {
            try {
                c.check("reverse-current breaker trips and the other strings supply the output",
                    combiner.tripped[0] && !combiner.closed[0] && combiner.closed.drop(1).all { it } && load.p > 175,
                    "${combiner.telemetry()} load=${load.p}")
                c.check("remote close cannot reset the tripped breaker", !combiner.setRemoteClosed(true), "")
            } finally { cleanup() }
        }
    }
}
