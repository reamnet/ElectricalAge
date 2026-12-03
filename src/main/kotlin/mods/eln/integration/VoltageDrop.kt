package mods.eln.integration

import mods.eln.api.Meters
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Utils
import mods.eln.sim.ElectricalLoad
import kotlin.math.abs

/** Donor voltage-sag and series-drop readout, using the destination's supported voltage tiers. */
object VoltageDrop {
    private val tiers = doubleArrayOf(48.0, 120.0, 230.0, 400.0, 800.0, 3200.0)
    private const val WARN = .05

    internal fun systemVoltage(voltage: Double): Double {
        val magnitude = abs(voltage)
        return tiers.firstOrNull { magnitude >= it * .7 && magnitude <= it * 1.15 } ?: 0.0
    }

    @JvmStatic fun estimate(load: ElectricalLoad): String? {
        val current = abs(load.i)
        val drop = 2 * current * load.rs
        if (current < .01 || !drop.isFinite() || drop <= 0) return null
        val system = systemVoltage(load.u)
        val sag = if (system > 0) (1 - abs(load.u) / system).coerceAtLeast(0.0) else 0.0
        val local = tr("%1$ across this conductor", Meters.volts(drop))
        if (system == 0.0 || sag == 0.0) return local
        val estimate = tr("%1$ below %2$", Utils.plotPercent(sag), Meters.volts(system))
        return (if (sag > WARN) "§6" else "") + "$local · $estimate"
    }
}
