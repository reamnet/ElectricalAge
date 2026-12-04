// GeneratorSet.kt from GrumpyDrago Electrical Age at aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.transparentnode.standby

import mods.eln.transparentnode.battery.AdvancedBatteryElement
import kotlin.math.max
import kotlin.math.min

/** Donor cranking, regulator and charge/standby timings, sampled from a connected managed bank. */
internal class DieselControl {
    private var lowSteps = 0
    private var fullTimer = 0.0
    private var busyTimer = 0.0
    private var charging = false

    fun charge(seconds: Double, banks: List<AdvancedBatteryElement>, watts: Double, ratedWatts: Double): Boolean {
        if (banks.isEmpty()) {
            reset()
            return false
        }
        if (!charging) {
            lowSteps = if (banks.any { it.bank.charge < RESTART_SOC }) lowSteps + 1 else 0
            charging = lowSteps >= AUTO_START_STEPS
        } else {
            val full = banks.all { it.bank.charge >= STOP_SOC } && watts < ratedWatts * AUTO_STOP_POWER
            if (full) {
                fullTimer += seconds
                busyTimer = 0.0
            } else {
                busyTimer += seconds
                if (busyTimer > AUTO_STOP_GRACE) fullTimer = 0.0
            }
            if (fullTimer > AUTO_STOP_TIME) reset()
        }
        return charging
    }

    fun reset() {
        lowSteps = 0
        fullTimer = 0.0
        busyTimer = 0.0
        charging = false
    }

    companion object {
        const val CRANK_TIME = 3.0
        const val REGULATOR_TIME = 0.8
        const val IDLE_FRACTION = 0.08
        private const val AUTO_START_STEPS = 3
        private const val AUTO_STOP_POWER = 0.05
        private const val AUTO_STOP_TIME = 30.0
        private const val AUTO_STOP_GRACE = 0.5
        // Flat lithium curves cannot reliably identify usable charge from terminal voltage.
        private const val RESTART_SOC = 0.25
        private const val STOP_SOC = 0.98

        fun regulate(emf: Double, target: Double, nominal: Double, seconds: Double): Double =
            if (emf < target) min(target, emf + nominal * seconds / REGULATOR_TIME)
            else max(target, emf - nominal * seconds / REGULATOR_TIME)
    }
}
