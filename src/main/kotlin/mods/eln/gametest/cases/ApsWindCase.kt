package mods.eln.gametest.cases

import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.node.voxel.AwgCablePart
import mods.eln.sim.ElectricalLoad
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Resistor
import mods.eln.sixnode.scada.DeviceRef
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.transparentnode.windturbine.WindTurbineElement
import net.minecraft.core.Direction
import kotlin.math.abs

class ApsWindCase : TestCase {
    override fun id() = "aps04_wind_paid_awg_load_and_feather"
    override fun width() = 24
    override fun height() = 12
    override fun depth() = 24
    override fun floorDepth() = depth()
    override fun ticks() = 245
    private lateinit var unit: WindTurbineElement
    private lateinit var resistor: Resistor
    private lateinit var controlledWind: IProcess
    private var wind = 13.0
    private var loadedWatts = 0.0

    override fun build(c: TestContext) {
        val pos = c.at(12, 1, 12)
        unit = c.placeTransparent(3140, pos) as WindTurbineElement
        val spoolType = mods.eln.sixnode.electricalcable.UtilityCables.all.first {
            it.sizeLabel == "8 AWG" && it.insulated && it.insulationVoltageRating == 600.0
        }
        val spool = spoolType.newItemStack()
        spoolType.setRemainingLengthMeters(spool, 4.0)
        val observer = pos.west()
        val placed = AwgCablePart.place(c.level(), observer, 0, 8, 16, 8, spool)
        c.check("one official AWG conductor reaches the west terminal", placed == null &&
            spoolType.getRemainingLengthMeters(spool) == 3.0, "$placed")
        var terminal: ElectricalLoad? = null
        requireNotNull(c.voxelAt(observer)).liveLinksForDiff { link ->
            if (link[3] == "AWG run") terminal = link[1] as ElectricalLoad
        }
        resistor = Resistor(requireNotNull(terminal), null).setR(5.5)
        Eln.simulator.addElectricalComponent(resistor)
        controlledWind = IProcess { unit.pmg.setWind(wind) }
        Eln.simulator.addSlowPreProcess(controlledWind)
        c.after(175) {
            loadedWatts = resistor.p
            c.check("the donor rotor drives a real load within the PMG ratings", loadedWatts in 30.0..1000.0 &&
                unit.pmg.speed > 0 && unit.pmg.terminal.u <= 58.4001, "load=$loadedWatts rotor=${unit.pmg.speed}")
            c.check("the installed SCADA entry exposes a real reading and contact",
                DeviceRef.of(unit)?.element(c.level()) === unit && ScadaDevices.contacts(unit).single().closed &&
                    unit.telemetry().readings.getValue("power_w") >= loadedWatts, unit.telemetry().toString())
            resistor.r = 1e10
        }
        c.after(190) { wind = 35.0 }
        c.after(215) {
            c.check("wind above the donor cut-out feathers the blades and an open load consumes no power",
                unit.pmg.pitch >= 89 && resistor.p < .001, "pitch=${unit.pmg.pitch} watts=${resistor.p}")
            unit.setRemoteClosed(false)
        }
    }

    override fun measure(c: TestContext) {
        try {
            c.check("authorized command path can isolate the installed turbine", !unit.isEnabled &&
                abs(unit.pmg.electricalPower) < .001, unit.telemetry().toString())
        } finally {
            Eln.simulator.removeSlowPreProcess(controlledWind)
            Eln.simulator.removeElectricalComponent(resistor)
            resistor.breakConnection()
        }
    }
}
