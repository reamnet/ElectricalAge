// The regulating relay from donor sixnode/breakerbox/UnitSubstation.kt at aac66a367484d6a838f48b823bd08ae30142146d (LGPL v3).
package mods.eln.utility.modular

/** Retains the donor deadband and time delay within the native transformer's qualified range. */
internal class TransformerTapRegulator {
    private var timer = 0.0
    private var direction = 0

    fun reset() {
        timer = 0.0
        direction = 0
    }

    fun step(seconds: Double, voltage: Double, nominal: Double, tap: Int): Int {
        val want = when {
            voltage < nominal * .5 -> 0
            voltage < nominal * (1 - BAND) -> 1
            voltage > nominal * (1 + BAND) -> -1
            else -> 0
        }
        val next = (tap + want).coerceIn(-4, 4)
        if (next == tap) {
            reset()
            return tap
        }
        if (want != direction) {
            timer = 0.0
            direction = want
        }
        timer += seconds
        if (timer < DELAY) return tap
        timer = 0.0
        return next
    }

    private companion object {
        const val BAND = .015
        const val DELAY = 5.0
    }
}
