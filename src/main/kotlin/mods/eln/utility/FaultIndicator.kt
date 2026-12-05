package mods.eln.utility

import net.minecraft.nbt.CompoundTag
import kotlin.math.abs

/** Donor SectionalizerElement indicator timing, adapted for a 120/240 V native secondary pole. */
class FaultIndicator(private val autoReset: Boolean = true) {
    var faultCurrent = 0.0
        private set
    private var resetTimer = 0.0
    var acknowledged = false
        private set
    var energized = false
        private set
    private var abovePickup = false
    val faultSeen get() = faultCurrent > 0.0

    fun step(dt: Double, amps: Double, volts: Double): Boolean {
        if (!dt.isFinite() || dt <= 0.0 || !amps.isFinite()) return false
        val current = abs(amps)
        val powered = volts.isFinite() && abs(volts) > 1.0
        val powerChanged = energized != powered
        energized = powered
        val pickup = current > RATED_CURRENT * FAULT_MULTIPLE
        val rising = pickup && !abovePickup
        abovePickup = pickup
        if (pickup) {
            resetTimer = 0.0
            val unacknowledged = rising && acknowledged
            if (rising) acknowledged = false
            if (current <= faultCurrent) return powerChanged || unacknowledged
            faultCurrent = current
            return true
        }
        if (autoReset && faultSeen && abs(volts) > 120.0 * .8) {
            resetTimer += dt
            if (resetTimer > RESET_TIME) return reset()
        } else resetTimer = 0.0
        return powerChanged && !autoReset
    }

    fun acknowledge(): Boolean {
        if (!faultSeen || acknowledged) return false
        acknowledged = true
        return true
    }

    fun reset(): Boolean {
        if (!autoReset && abovePickup) return false
        val changed = faultSeen
        faultCurrent = 0.0
        acknowledged = false
        resetTimer = 0.0
        return changed
    }

    fun read(tag: CompoundTag) {
        faultCurrent = tag.getDoubleOr("faultCurrent", 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        resetTimer = tag.getDoubleOr("indicatorResetTime", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, RESET_TIME) ?: 0.0
        acknowledged = faultSeen && tag.getBooleanOr("acknowledged", false)
    }

    fun write(tag: CompoundTag) {
        tag.putDouble("faultCurrent", faultCurrent)
        tag.putDouble("indicatorResetTime", resetTimer)
        tag.putBoolean("acknowledged", acknowledged)
    }

    companion object {
        const val RATED_CURRENT = 20.0
        const val FAULT_MULTIPLE = 2.0
        const val RESET_TIME = 30.0
    }
}
