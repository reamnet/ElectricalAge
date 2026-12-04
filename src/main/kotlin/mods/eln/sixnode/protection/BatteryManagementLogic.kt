// Ported from Electrical Age's 1.21.1 expansion, aac66a367484d6a838f48b823bd08ae30142146d. LGPL-3.0.
package mods.eln.sixnode.protection

import net.minecraft.nbt.CompoundTag
import kotlin.math.abs

/**
 * Keeps a battery inside its safe window: it disconnects the load when the battery runs low (and lets a charger
 * through), stops charging when it is full (and still lets the load draw), and opens on overcurrent.
 */
class BatteryManagementLogic {
    enum class State { NORMAL, LOW, HIGH, FAULT }

    var nominalVoltage = 50.0
    /** Fractions of the nominal voltage. */
    var lowCutoff = 0.9
    var reconnect = 1.0
    var highCutoff = 1.08
    var highResume = 1.03
    /** Amps; 0 to use [defaultCurrentLimit]. */
    var currentLimit = 0.0
    var defaultCurrentLimit = 1.0

    var state = State.NORMAL
    var closed = true
        private set
    private var faultTimer = 0.0

    val effectiveCurrentLimit get() = if (currentLimit > 0) currentLimit else defaultCurrentLimit

    /** [battery] and [load] are the voltages on both sides; [current] flows from battery to load. */
    fun step(dt: Double, battery: Double, load: Double, current: Double) {
        if (abs(current) > effectiveCurrentLimit && closed) {
            state = State.FAULT
            faultTimer = FAULT_RETRY
        }
        when (state) {
            State.FAULT -> {
                closed = false
                faultTimer -= dt
                if (faultTimer <= 0) state = State.NORMAL
            }
            State.NORMAL -> {
                closed = true
                if (battery < lowCutoff * nominalVoltage) state = State.LOW
                else if (battery > highCutoff * nominalVoltage) state = State.HIGH
            }
            State.LOW -> {
                // Open to the load, but a charger on the load side may push current in.
                closed = if (closed) current < -MIN_CURRENT else load > battery + DEAD_BAND
                if (battery >= reconnect * nominalVoltage && !closed) state = State.NORMAL
            }
            State.HIGH -> {
                // Open to the charger, but a load may still draw.
                closed = if (closed) current > MIN_CURRENT else battery > load + DEAD_BAND
                if (battery < highResume * nominalVoltage) state = State.NORMAL
            }
        }
    }

    /** A rough state of charge, from the voltage between the two cutoffs. */
    fun chargeEstimate(battery: Double): Double =
        ((battery / nominalVoltage - lowCutoff) / (highResume - lowCutoff)).coerceIn(0.0, 1.0)

    fun writeToNBT(nbt: CompoundTag) {
        nbt.putDouble("nominal", nominalVoltage)
        nbt.putDouble("low", lowCutoff)
        nbt.putDouble("high", highCutoff)
        nbt.putDouble("limit", currentLimit)
        nbt.putByte("state", state.ordinal.toByte())
        nbt.putBoolean("closed", closed)
        nbt.putDouble("faultTimer", faultTimer)
    }

    fun readFromNBT(nbt: CompoundTag) {
        nominalVoltage = nbt.getDoubleOr("nominal", nominalVoltage).takeIf { it.isFinite() && it in 12.0..800.0 } ?: nominalVoltage
        val low = nbt.getDoubleOr("low", lowCutoff)
        val high = nbt.getDoubleOr("high", highCutoff)
        if (low in 0.5..1.0 && high in 1.01..1.25) {
            lowCutoff = low
            highCutoff = high
            reconnect = minOf(low + 0.1, 1.0)
            highResume = maxOf(low + 0.01, high - 0.05)
        }
        currentLimit = nbt.getDoubleOr("limit", 0.0).takeIf { it.isFinite() && it >= 0 } ?: 0.0
        state = State.entries.getOrElse(nbt.getByteOr("state", 0).toInt()) { State.NORMAL }
        closed = nbt.getBooleanOr("closed", true)
        faultTimer = nbt.getDoubleOr("faultTimer", if (state == State.FAULT) FAULT_RETRY else 0.0)
            .takeIf { it in 0.0..FAULT_RETRY } ?: FAULT_RETRY
    }

    companion object {
        const val MIN_CURRENT = 0.05
        const val DEAD_BAND = 0.5
        const val FAULT_RETRY = 5.0
    }
}
