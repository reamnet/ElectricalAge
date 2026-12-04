package mods.eln.gametest.cases

import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.oil.Oil
import mods.eln.sim.ElectricalConnection
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Component
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.VoltageSource
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.AdvancedStorage
import mods.eln.transparentnode.battery.BatteryFamily
import mods.eln.transparentnode.standby.AtsElement
import mods.eln.transparentnode.standby.GeneratorTier
import mods.eln.transparentnode.standby.StandbyGeneratorElement
import mods.eln.transparentnode.standby.StandbyMode
import mods.eln.transparentnode.standby.StandbyTank
import net.neoforged.neoforge.fluids.FluidStack

object ApsDieselCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(Transfer(), Charge())

    private abstract class Case : TestCase {
        override fun width() = 24
        override fun height() = 12
        override fun depth() = 24
        override fun floorDepth() = depth()
        private val parts = mutableListOf<Component>()
        protected lateinit var generator: StandbyGeneratorElement
        protected val engine get() = generator.unit

        override fun build(c: TestContext) {
            generator = c.placeTransparent(GeneratorTier.DIESEL_SMALL.lookup, c.at(10, 1, 10)) as StandbyGeneratorElement
            val tank = (engine.fuel as StandbyTank).tank
            c.check("diesel tier progression retains donor size and efficiency ordering",
                GeneratorTier.entries.mapNotNull { it.diesel }.zipWithNext().all { (a,b) -> b.watts > a.watts && b.efficiency > a.efficiency }, "")
            c.check("tank rejects gasoline and accepts diesel", tank.fill(FluidStack(Oil.Cut.GASOLINE.source.get(), 1000), true) == 0 &&
                tank.fill(FluidStack(Oil.Cut.DIESEL.source.get(), 3000), true) == 3000, "")
        }

        protected fun <T : Component> add(part: T): T = part.also { parts.add(it); Eln.simulator.addElectricalComponent(it) }

        protected fun cleanup() {
            for (part in parts.asReversed()) {
                Eln.simulator.removeElectricalComponent(part)
                if (part is mods.eln.sim.mna.component.Bipole) part.breakConnection()
            }
        }
    }

    private class Transfer : Case() {
        override fun id() = "aps04_diesel_ats_start_return_fuel"
        override fun ticks() = 390
        private lateinit var ats: AtsElement
        private lateinit var load: Resistor
        private val mains = ElectricalLoad().apply { rs = .001 }
        private var initial = 0.0
        private var energy = 0.0
        private val meter = IProcess { dt -> energy += engine.watts * dt }

        override fun build(c: TestContext) {
            super.build(c)
            ats = c.placeTransparent((124 shl 6) + 6, c.at(4, 1, 4)) as AtsElement
            ats.unit.setVoltage(400.0)
            ats.unit.channel = id()
            engine.channel = id()
            Eln.simulator.addElectricalLoad(mains)
            val supply = add(VoltageSource("APS diesel mains", mains, null).setU(400.0))
            add(Resistor(mains, ats.unit.mains).setR(.025))
            add(Resistor(engine.output, ats.unit.backup).setR(.025))
            load = add(Resistor(ats.unit.output, null).setR(40.0))
            initial = engine.fuel.availableJoules
            Eln.simulator.addElectricalProcess(meter)
            c.after(40) {
                c.check("engine stands by while mains serves the load", ats.unit.mainContact.closed && !engine.running && engine.fuel.availableJoules == initial, ats.unit.status)
                supply.u = 0.0
            }
            c.after(168) {
                c.check("ATS requests the diesel, isolates failed mains and supplies the load",
                    engine.running && ats.unit.backupContact.closed && !ats.unit.mainContact.closed && load.p in 3850.0..4001.0,
                    "${ats.unit.status} ${engine.status} ${load.p}")
                c.check("SCADA shows accepted generation and the available control",
                    generator.telemetry().readings.getValue("power_w") > load.p && ScadaDevices.contacts(generator).single().closed, generator.telemetry().toString())
                supply.u = 400.0
            }
        }

        override fun measure(c: TestContext) {
            try {
                val consumed = initial - engine.fuel.availableJoules
                c.check("mains returns and the diesel stops", ats.unit.mainContact.closed && !ats.unit.backupContact.closed && !engine.running, "${ats.unit.status} ${engine.status}")
                c.check("accepted generation and crank/idle work debit fuel", energy > 1000 && consumed > energy, "fuel work=$consumed generated=$energy")
            } finally {
                Eln.simulator.removeElectricalProcess(meter)
                cleanup()
                Eln.simulator.removeElectricalLoad(mains)
            }
        }
    }

    private class Charge : Case() {
        override fun id() = "aps04_diesel_charges_managed_container"
        override fun ticks() = 850
        private lateinit var bank: AdvancedBatteryElement
        private var initial = 0.0

        override fun build(c: TestContext) {
            super.build(c)
            bank = c.placeTransparent(AdvancedStorage.containerId(BatteryFamily.LIFEPO4), c.at(17, 1, 8)) as AdvancedBatteryElement
            add(ElectricalConnection(engine.output, bank.plus))
            add(ElectricalConnection(requireNotNull(generator.batteryReturn), bank.minus))
            bank.bank.transfer(.10 * bank.bank.capacity)
            initial = bank.bank.energy
            engine.mode = StandbyMode.BATTERY
            c.after(130) {
                c.check("low managed battery starts the generator and stores real work",
                    engine.running && bank.bank.energy > initial + 100 && engine.watts > 100 && -bank.terminalWatts <= engine.watts + 1,
                    "${engine.status} ${engine.watts} ${bank.terminalWatts} J ${bank.bank.energy - initial} " +
                        "SOC ${bank.bank.charge} target ${engine.batteryTarget} demand ${engine.batteryDemand} faults ${engine.fault}/${bank.fault}")
                bank.bank.transfer(bank.bank.capacity)
            }
        }

        override fun measure(c: TestContext) {
            try {
                c.check("fully charged BMS ends the donor standby cycle", !engine.running && engine.status == "STANDBY",
                    "${engine.status} ${engine.fault} ${bank.bank.charge}")
            } finally { cleanup() }
        }
    }
}
