// Donor RenewableSources.kt at aac66a367484d6a838f48b823bd08ae30142146d, LGPL v3.
package mods.eln.sim.renewable

import mods.eln.sim.IProcess
import mods.eln.sim.mna.SubSystem
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sim.mna.state.State
import mods.eln.sim.power.ConservativePowerProcess
import mods.eln.sim.power.commandMatches
import mods.eln.sim.power.pendingSourcePower
import mods.eln.sim.power.probePort
import net.minecraft.nbt.CompoundTag
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * The power coefficient of a three-bladed rotor against tip speed ratio and pitch, by the usual empirical fit
 * (Heier). It peaks near 0.48 at a tip speed ratio of 8 with the blades flat.
 */
object RotorAerodynamics {
    fun powerCoefficient(tipSpeedRatio: Double, pitchDegrees: Double): Double {
        if (tipSpeedRatio <= 0) return 0.0
        val b = pitchDegrees
        val inv = 1 / (tipSpeedRatio + 0.08 * b) - 0.035 / (b * b * b + 1)
        if (inv <= 0) return 0.0
        val cp = 0.5176 * (116 * inv - 0.4 * b - 5) * exp(-21 * inv) + 0.0068 * tipSpeedRatio
        return cp.coerceAtLeast(0.0)
    }

    const val OPTIMAL_TIP_SPEED_RATIO = 8.1
    const val AIR_DENSITY = 1.225
    const val MAX_CP = 0.48
}

/**
 * A wind turbine with a permanent-magnet generator: the rotor speeds up until the torque of the generator, which
 * grows with the current it delivers, balances that of the wind. The blades pitch to hold the rated speed in strong
 * wind and feather above the cut-out speed.
 */
class PmgWindSource(
    name: String, private val pin: State,
    /** Electrical power at [ratedWind], in W. */
    val ratedPower: Double,
    val ratedWind: Double,
    /** Voltage of the battery bank it is made for. */
    val systemVoltage: Double,
    val cutOutWind: Double
) : ConservativePowerProcess {
    val terminal = SwitchableVoltageSource(name).apply { connectTo(pin, null) }
    var armed = true
    private var command = 0.0
    private var currentLimit = 0.0
    private var step = .05
    private val maxVoltage = 58.4
    /** Sized so that the rotor gives the rated power at the rated wind at the best tip speed ratio. */
    val radius = Math.sqrt(ratedPower / (0.5 * RotorAerodynamics.AIR_DENSITY * ratedWind.pow(3) * RotorAerodynamics.MAX_CP * 0.92) / PI)
    val ratedSpeed = RotorAerodynamics.OPTIMAL_TIP_SPEED_RATIO * ratedWind / radius
    /** EMF per rad/s: 1.4 times the system voltage at the rated speed. */
    private val emfConstant = 1.4 * systemVoltage / ratedSpeed
    private val windingResistance = 0.08 * systemVoltage * systemVoltage / ratedPower
    /** Inertia for a time constant of a few seconds. */
    private val inertia = 2 * 4.0 * ratedPower / (ratedSpeed * ratedSpeed)

    var wind = 0.0
        private set
    var speed = 0.0
        private set
    var pitch = 0.0
        private set
    /** The current it delivers; the voltage source's own current has the MNA's sign. */
    val outputCurrent get() = terminal.i.coerceAtLeast(0.0)
    private var gust = 0.0
    private val random = Random(System.nanoTime())

    fun setWind(meanWind: Double) {
        wind = max(0.0, meanWind * (1 + gust))
    }

    val emf get() = emfConstant * speed

    override fun beginStep(seconds: Double) {
        step = seconds
    }

    override fun prepareStep() {
        terminal.enabled = armed && emf > 0.001
        if (terminal.enabled) terminal.u = minOf(emf, maxVoltage)
    }

    override fun rootSystemPreStepProcess() {
        val t = probePort(pin, null, terminal)
        val e = emf
        val ceiling = minOf(e, maxVoltage)
        // The donor's rectifier and winding equation, bounded by accepted mechanical work.
        if (!armed || ceiling <= t.volts || !t.volts.isFinite() || t.ohms.isNaN() || t.ohms <= 0 || e <= 0) {
            terminal.enabled = false
            return
        }
        currentLimit = minOf(ratedPower / systemVoltage, .5 * inertia * speed * speed / (step * e))
        if (t.ohms.isInfinite() || t.ohms >= 1e18) {
            command = ceiling
        } else {
            val amps = minOf((e - t.volts) / (windingResistance + t.ohms), currentLimit)
            val powerVoltage = (t.volts + kotlin.math.hypot(t.volts, 2 * sqrt(ratedPower * t.ohms))) / 2
            command = minOf(ceiling, t.volts + amps * t.ohms, powerVoltage).coerceAtLeast(0.0)
        }
        terminal.u = command
        terminal.enabled = command > t.volts && command > 0
    }

    override fun acceptsCandidate(): Boolean {
        if (!terminal.enabled) return true
        val system = terminal.subSystem ?: return false
        val amps = -system.pendingValue(terminal.currentState)
        return commandMatches(terminal.u, command) && amps in -1e-8..currentLimit * 1.000001 &&
            pendingSourcePower(terminal) in -1e-6..(ratedPower * 1.000001)
    }

    override fun failClosed() { terminal.enabled = false }
    override fun isolatesLoadOnFailure() = true
    override fun connectedSystems(): Set<SubSystem> = setOfNotNull(pin.subSystem)
    override fun trialSources() = listOf(terminal)
    override fun iterationRegion() = if (terminal.enabled) "WIND" else "OPEN"

    /** The mechanics, once per electrical step. */
    val rotor = IProcess { dt -> stepRotor(dt) }

    private fun stepRotor(dt: Double) {
        gust = (gust * (1 - 0.2 * dt) + (random.nextDouble() - 0.5) * 0.08 * Math.sqrt(dt)).coerceIn(-0.3, 0.3)
        val area = PI * radius * radius
        val feathered = wind > cutOutWind
        // Pitch control: hold the rated speed, feather in a storm, flatten out when it is slow.
        val targetPitch = when {
            feathered -> 90.0
            speed > ratedSpeed * 1.02 -> pitch + 25 * dt * (speed / ratedSpeed - 1) * 10
            else -> pitch - 4 * dt
        }
        pitch = targetPitch.coerceIn(0.0, 90.0)
        val lambda = if (wind > 0.1) speed * radius / wind else 0.0
        val aeroPower = 0.5 * RotorAerodynamics.AIR_DENSITY * area * wind.pow(3) * RotorAerodynamics.powerCoefficient(lambda, pitch)
        // The fit gives almost nothing at low tip speed ratios, where real blades still give start-up torque.
        val startTorque = 0.02 * area * wind * wind * (1 - pitch / 90) * max(0.0, 1 - lambda / 4)
        val aeroTorque = (if (speed > 0.5) aeroPower / speed else 0.0) + startTorque
        val generatorTorque = emfConstant * outputCurrent
        val friction = 0.01 * ratedPower / ratedSpeed * (if (speed > 0) 1 else 0) + (if (feathered) 0.2 * ratedPower / ratedSpeed else 0.0)
        speed = max(0.0, speed + (aeroTorque - generatorTorque - friction) / inertia * dt)
        speed = min(speed, ratedSpeed * 2)
    }

    val electricalPower get() = terminal.p.coerceAtLeast(0.0)
    val lossWatts get() = (emf * outputCurrent - electricalPower).coerceAtLeast(0.0)

    fun readFromNBT(nbt: CompoundTag, str: String) {
        speed = nbt.getDoubleOr(str + "rotorSpeed", 0.0).takeIf { it in 0.0..(ratedSpeed * 2) } ?: 0.0
        pitch = nbt.getDoubleOr(str + "rotorPitch", 0.0).takeIf { it in 0.0..90.0 } ?: 0.0
    }

    fun writeToNBT(nbt: CompoundTag, str: String) {
        nbt.putDouble(str + "rotorSpeed", speed)
        nbt.putDouble(str + "rotorPitch", pitch)
    }
}
