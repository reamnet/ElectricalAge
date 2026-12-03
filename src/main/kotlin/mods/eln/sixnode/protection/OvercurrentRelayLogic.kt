package mods.eln.sixnode.protection

import mods.eln.i18n.I18N.tr
import mods.eln.network.ClientValues
import net.minecraft.nbt.CompoundTag
import kotlin.math.abs
import kotlin.math.pow

// Adapted from the pinned donor OvercurrentRelay.kt under LGPL v3.
/** Inverse-time curves of IEC 60255, and a definite-time one. */
enum class TripCurve(val shortName: String) {
    STANDARD_INVERSE("SI"),
    VERY_INVERSE("VI"),
    EXTREMELY_INVERSE("EI"),
    DEFINITE_TIME("DT");

    /** Seconds to trip at [multiple] times the pickup current, with time multiplier [tms]; infinite below pickup. */
    fun tripTime(multiple: Double, tms: Double): Double {
        if (multiple <= 1.0) return Double.POSITIVE_INFINITY
        return when (this) {
            STANDARD_INVERSE -> tms * 0.14 / (multiple.pow(0.02) - 1)
            VERY_INVERSE -> tms * 13.5 / (multiple - 1)
            EXTREMELY_INVERSE -> tms * 80.0 / (multiple * multiple - 1)
            DEFINITE_TIME -> tms
        }
    }

    fun displayName(): String = when (this) {
        STANDARD_INVERSE -> tr("Standard inverse")
        VERY_INVERSE -> tr("Very inverse")
        EXTREMELY_INVERSE -> tr("Extremely inverse")
        DEFINITE_TIME -> tr("Definite time")
    }
}

/**
 * The relay without the world around it: an inverse-time overcurrent element, an instantaneous element and an
 * auto-recloser, as on distribution feeders.
 */
class OvercurrentRelayLogic {
    enum class State { CLOSED, OPEN, RECLOSING, LOCKED_OUT }

    /** Pickup current in A; 0 to use [defaultPickup]. */
    var pickup = 0.0
    var defaultPickup = 1.0
    var tms = 0.1
    var curve = TripCurve.STANDARD_INVERSE
    /** Trips at once at this multiple of the pickup current; 0 for off. */
    var instantaneous = 8.0
    /** How many times it closes again after a trip before it locks out. */
    var recloseShots = 0
    var recloseDelay = 5.0
    /** After this long without a trip, the shots count from zero again. */
    var reclaimTime = 30.0

    var state = State.OPEN
    /** How far towards a trip the time element has got, 0 to 1. */
    var progress = 0.0
        private set
    var shotsUsed = 0
        private set
    private var timer = 0.0
    var lastTripCurrent = 0.0
        private set

    val effectivePickup: Double
        get() = if (pickup > 0) pickup else defaultPickup

    val closed: Boolean
        get() = state == State.CLOSED

    /** Seconds until it trips at [current], or infinity. */
    fun timeToTrip(current: Double): Double {
        val m = abs(current) / effectivePickup
        if (instantaneous > 0 && m >= instantaneous) return 0.0
        val t = curve.tripTime(m, tms)
        return if (t.isInfinite()) t else t * (1 - progress)
    }

    /** Advances by [dt] seconds with [current] flowing; [blocked] is the remote trip input. */
    fun step(dt: Double, current: Double, blocked: Boolean) {
        if (!dt.isFinite() || dt <= 0.0 || !current.isFinite()) return
        when (state) {
            State.CLOSED -> {
                if (blocked) {
                    state = State.OPEN
                    progress = 0.0
                    return
                }
                val m = abs(current) / effectivePickup
                if (instantaneous > 0 && m >= instantaneous) {
                    trip(current)
                    return
                }
                val t = curve.tripTime(m, tms)
                if (t.isFinite()) {
                    progress += dt / t
                    if (progress >= 1.0) {
                        trip(current)
                        return
                    }
                } else {
                    // An induction disc runs back once the current falls below pickup.
                    progress = (progress - dt / RESET_TIME).coerceAtLeast(0.0)
                }
                if (shotsUsed > 0) {
                    timer -= dt
                    if (timer <= 0) shotsUsed = 0
                }
            }
            State.RECLOSING -> {
                if (blocked) {
                    state = State.OPEN
                    return
                }
                timer -= dt
                if (timer <= 0) {
                    shotsUsed++
                    state = State.CLOSED
                    progress = 0.0
                    timer = reclaimTime
                }
            }
            State.OPEN, State.LOCKED_OUT -> {}
        }
    }

    private fun trip(current: Double) {
        lastTripCurrent = abs(current)
        progress = 0.0
        if (shotsUsed < recloseShots) {
            state = State.RECLOSING
            timer = recloseDelay
        } else {
            state = State.LOCKED_OUT
        }
    }

    /** The operator closes it, which also resets a lockout. */
    fun close() {
        state = State.CLOSED
        progress = 0.0
        shotsUsed = 0
    }

    fun open() {
        state = State.OPEN
        progress = 0.0
    }

    fun writeToNBT(nbt: CompoundTag) {
        nbt.putDouble("pickup", pickup)
        nbt.putDouble("tms", tms)
        nbt.putByte("curve", curve.ordinal.toByte())
        nbt.putDouble("instantaneous", instantaneous)
        nbt.putByte("shots", recloseShots.toByte())
        nbt.putDouble("recloseDelay", recloseDelay)
        nbt.putByte("state", state.ordinal.toByte())
        nbt.putDouble("progress", progress)
        nbt.putByte("shotsUsed", shotsUsed.toByte())
        nbt.putDouble("timer", timer)
        nbt.putDouble("lastTripCurrent", lastTripCurrent)
    }

    fun readFromNBT(nbt: CompoundTag) {
        pickup = ClientValues.load(nbt.getDoubleOr("pickup", 0.0), 0.0, OvercurrentRelayElement.MAX_PICKUP, 0.0)
        tms = ClientValues.load(nbt.getDoubleOr("tms", 0.1), 0.01, 10.0, 0.1)
        curve = TripCurve.entries.getOrElse(nbt.getByteOr("curve", 0).toInt()) { TripCurve.STANDARD_INVERSE }
        instantaneous = ClientValues.load(nbt.getDoubleOr("instantaneous", 8.0), 0.0, 50.0, 8.0)
        recloseShots = nbt.getByteOr("shots", 0).toInt().coerceIn(0, MAX_SHOTS)
        recloseDelay = ClientValues.load(nbt.getDoubleOr("recloseDelay", 5.0), 0.2, 120.0, 5.0)
        state = State.entries.getOrElse(nbt.getByteOr("state", 0).toInt()) { State.OPEN }
        progress = ClientValues.load(nbt.getDoubleOr("progress", 0.0), 0.0, 1.0, 0.0)
        shotsUsed = nbt.getByteOr("shotsUsed", 0).toInt().coerceIn(0, MAX_SHOTS)
        timer = ClientValues.load(nbt.getDoubleOr("timer", 0.0), 0.0, 120.0, 0.0)
        lastTripCurrent = ClientValues.load(nbt.getDoubleOr("lastTripCurrent", 0.0), 0.0, Double.MAX_VALUE, 0.0)
    }

    companion object {
        const val RESET_TIME = 2.0
        const val MAX_SHOTS = 3
    }
}
