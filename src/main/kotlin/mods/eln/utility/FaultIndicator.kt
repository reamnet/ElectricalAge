package mods.eln.utility

import net.minecraft.nbt.CompoundTag
import kotlin.math.abs

/** Donor SectionalizerElement indicator timing, adapted for a 120/240 V native secondary pole. */
class FaultIndicator {
    var faultCurrent = 0.0
        private set
    private var resetTimer = 0.0
    val faultSeen get() = faultCurrent > 0.0

    fun step(dt: Double, amps: Double, volts: Double): Boolean {
        if (!dt.isFinite() || dt <= 0.0 || !amps.isFinite()) return false
        val current = abs(amps)
        if (current > RATED_CURRENT * FAULT_MULTIPLE) {
            resetTimer = 0.0
            if (current <= faultCurrent) return false
            faultCurrent = current
            return true
        }
        if (faultSeen && abs(volts) > 120.0 * .8) {
            resetTimer += dt
            if (resetTimer > RESET_TIME) return reset()
        } else resetTimer = 0.0
        return false
    }

    fun reset(): Boolean {
        val changed = faultSeen
        faultCurrent = 0.0
        resetTimer = 0.0
        return changed
    }

    fun read(tag: CompoundTag) {
        faultCurrent = tag.getDoubleOr("faultCurrent", 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        resetTimer = tag.getDoubleOr("indicatorResetTime", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, RESET_TIME) ?: 0.0
    }

    fun write(tag: CompoundTag) {
        tag.putDouble("faultCurrent", faultCurrent)
        tag.putDouble("indicatorResetTime", resetTimer)
    }

    companion object {
        const val RATED_CURRENT = 20.0
        const val FAULT_MULTIPLE = 2.0
        const val RESET_TIME = 30.0
    }
}
