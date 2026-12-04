// From donor sixnode/breakerbox/BreakerBox.kt at aac66a367484d6a838f48b823bd08ae30142146d (LGPL v3).
package mods.eln.utility.distribution

import net.minecraft.nbt.CompoundTag
import kotlin.math.abs
import kotlin.math.max

/** Thermal-magnetic protection for independent adjustable breakers. */
class BreakerBoxLogic(
    /** The ratings it can be set to, in amps: up to what the lines of its voltage are made for. */
    val ratings: DoubleArray = DEFAULT_RATINGS,
    defaultRating: Double = 16.0,
    /** How many breakers. */
    val lines: Int,
    /**
     * Seconds a short circuit must last before the instant trip acts: 0 for a breaker box's, a little more for the
     * boards upstream of it, so that the breaker nearest a fault trips first and the others hold (discrimination).
     */
    val instantDelay: Double = 0.0,
    /** Stretches the overload curve: above 1 it trips later than a breaker box's on the same overload. */
    val tripTimeScale: Double = 1.0
) {
    enum class State { ON, OFF, TRIPPED }

    val state = Array(lines) { State.ON }
    val rating = IntArray(lines) { ratings.indices.minBy { abs(ratings[it] - defaultRating) } }
    /** How far each thermal element is towards tripping, 0 to 1. */
    val heat = DoubleArray(lines)
    /** The current each last tripped at. */
    val tripCurrent = DoubleArray(lines)
    /** Seconds each has seen a short circuit, against [instantDelay]. */
    private val shortTime = DoubleArray(lines)

    fun ratedCurrent(line: Int) = ratings[rating[line]]

    fun closed(line: Int) = state[line] == State.ON

    /** Advances breaker [line] carrying [current] by [dt]; returns true when it trips. */
    fun step(line: Int, current: Double, dt: Double): Boolean {
        val ratio = abs(current) / ratedCurrent(line)
        if (state[line] != State.ON) {
            heat[line] = max(0.0, heat[line] - dt / COOL_TIME)
            return false
        }
        if (ratio >= MAGNETIC_TRIP) {
            shortTime[line] += dt
            // Waiting out its delay, it is the instant trip that decides, not the thermal element.
            return if (shortTime[line] >= instantDelay) trip(line, current) else false
        }
        shortTime[line] = 0.0
        heat[line] = if (ratio > THERMAL_PICKUP) heat[line] + dt / tripTime(ratio)
        else max(0.0, heat[line] - dt / COOL_TIME)
        return if (heat[line] >= 1) trip(line, current) else false
    }

    private fun trip(line: Int, current: Double): Boolean {
        shortTime[line] = 0.0
        state[line] = State.TRIPPED
        tripCurrent[line] = abs(current)
        return true
    }

    /** The handle: on goes off, off or tripped goes on (a tripped breaker resets by being switched on). */
    fun toggle(line: Int) {
        state[line] = if (state[line] == State.ON) State.OFF else State.ON
    }

    fun cycleRating(line: Int, up: Boolean) {
        rating[line] = Math.floorMod(rating[line] + if (up) 1 else -1, ratings.size)
    }

    /** Seconds it takes to trip at [ratio] times its rating from cold; 0 for at once, infinite for never. */
    fun tripTime(ratio: Double): Double = when {
        ratio >= MAGNETIC_TRIP -> 0.0
        ratio <= THERMAL_PICKUP -> Double.POSITIVE_INFINITY
        // From MAX_TRIP_TIME just above the pickup down to nothing at the magnetic trip.
        else -> tripTimeScale * MAX_TRIP_TIME * Math.pow((MAGNETIC_TRIP - ratio) / (MAGNETIC_TRIP - THERMAL_PICKUP), 1.5)
    }

    /** [prefix] keeps the keys of two sets of breakers in one part apart. */
    fun writeToNBT(nbt: CompoundTag, prefix: String = "") {
        nbt.putByteArray(prefix + "states", ByteArray(lines) { state[it].ordinal.toByte() })
        nbt.putByteArray(prefix + "ratings", ByteArray(lines) { rating[it].toByte() })
        for (i in 0 until lines) nbt.putDouble(prefix + "heat$i", heat[i])
    }

    fun readFromNBT(nbt: CompoundTag, prefix: String = "") {
        val s = nbt.getByteArray(prefix + "states").orElseGet { ByteArray(0) }
        val r = nbt.getByteArray(prefix + "ratings").orElseGet { ByteArray(0) }
        for (i in 0 until lines) {
            if (i < s.size) state[i] = State.entries.getOrElse(s[i].toInt()) { State.OFF }
            if (i < r.size) rating[i] = r[i].toInt().coerceIn(0, ratings.size - 1)
            heat[i] = nbt.getDoubleOr(prefix + "heat$i", 0.0).takeIf { it.isFinite() }?.coerceIn(0.0, 1.0) ?: 0.0
        }
    }

    companion object {
        /** The ratings of the 50 V box, whose lines are made for 20 A. */
        val DEFAULT_RATINGS = doubleArrayOf(2.0, 4.0, 6.0, 10.0, 13.0, 16.0, 20.0)
        /** Up to this many times its rating it never trips. */
        const val THERMAL_PICKUP = 1.13
        /** The longest it takes to trip, in seconds, just above [THERMAL_PICKUP]; about 3.4 s at twice its rating. */
        const val MAX_TRIP_TIME = 5.0
        /** Seconds for a hot element to cool back down. */
        const val COOL_TIME = 30.0
        /** From this many times its rating it trips at once. */
        const val MAGNETIC_TRIP = 5.0
    }
}

