package mods.eln.transparentnode.battery

import mods.eln.sim.mna.SubSystem
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sim.mna.state.State
import mods.eln.sim.power.ConservativePowerProcess
import mods.eln.sim.power.commandMatches
import mods.eln.sim.power.probePort
import kotlin.math.abs

/** Reuses the converter solver's trial boundary to enforce the cell's budget before work is delivered. */
internal class BatteryBankPort(
    private val bank: BatteryBank,
    private val positive: State,
    private val negative: State,
    private val terminalPositive: State,
    private val terminalNegative: State,
    val source: SwitchableVoltageSource,
    private val available: () -> Boolean,
    private val cellTemperature: () -> Double
) : ConservativePowerProcess {
    private val profile get() = bank.profile
    private var step = 0.05
    private var command = 0.0
    private var chargeLimit = 0.0
    private var dischargeLimit = 0.0
    private var retryRemaining = 0.0
    var fault = ""
        private set
    var limited = false
        private set
    /** At low state of charge a managed charger still has a positive work threshold. */
    private var emf = 0.0
    private var candidateFault = ""
    private var retryWithCell = false
    val cellWatts get() = source.i * emf
    val canClose get() = fault.isEmpty() && candidateFault.isEmpty()

    private fun voltageFault(volts: Double) = when {
        volts > profile.voltage * 1.23 -> "OVERVOLTAGE"
        volts < -profile.voltage * 0.1 -> "REVERSE_POLARITY"
        else -> ""
    }

    override fun beginStep(seconds: Double) {
        step = seconds
        retryRemaining = (retryRemaining - seconds).coerceAtLeast(0.0)
        if (retryRemaining == 0.0) fault = ""
        candidateFault = ""
        retryWithCell = false
        limited = false
        val temperature = cellTemperature()
        emf = maxOf(bank.voltage, profile.voltageAt(0.08))
        val coldCharge = if (!profile.chemistry.coldChargeDamage || temperature >= 0) 1.0
            else if (temperature >= -10) 0.25 else 0.0
        chargeLimit = minOf(profile.ratedAmps * coldCharge, (bank.capacity - bank.energy) / (emf * step))
        dischargeLimit = minOf(profile.ratedAmps, (bank.energy - bank.dischargeReserve) / (emf * step)).coerceAtLeast(0.0)
    }

    override fun prepareStep() {
        val canSeed = available() && fault.isEmpty() && dischargeLimit > 1e-9
        if (canSeed && !source.enabled) source.u = emf
        source.enabled = canSeed
    }

    override fun rootSystemPreStepProcess() {
        if (!available() || fault.isNotEmpty()) {
            source.enabled = false
            return
        }
        val port = probePort(positive, negative, source)
        if (!port.volts.isFinite() || !port.ohms.isFinite() || port.ohms <= 0.0) {
            source.enabled = false
            return
        }
        val natural = (emf - port.volts) / port.ohms
        val predictedVoltageFault = voltageFault(port.volts)
        if (predictedVoltageFault.isNotEmpty() && retryWithCell) {
            // The isolated trial already found a safe terminal voltage. Let this trial
            // use the cell voltage while the other controllers settle against the bank.
            candidateFault = ""
            command = emf
            source.u = command
            source.enabled = true
            return
        }
        candidateFault = predictedVoltageFault.ifEmpty {
            if (dischargeLimit > 1e-9 && natural > profile.ratedAmps * 2.5) "OVERCURRENT" else ""
        }
        // Keep a conservative current-limited branch during an overcurrent trial. Another
        // controlled converter may still be iterating toward its own safe current. If the
        // accepted operating point still sees a short, finishStep latches the normal fault.
        if (candidateFault.isNotEmpty() && candidateFault != "OVERCURRENT") {
            source.enabled = false
            return
        }
        // Keep source and cell work within the rating. The difference caused by limiting becomes heat.
        val powerLimitedAmps = profile.power / maxOf(emf, abs(port.volts))
        val amps = natural.coerceIn(-minOf(chargeLimit, powerLimitedAmps), minOf(dischargeLimit, powerLimitedAmps))
        limited = abs(amps - natural) > 0.01 && abs(amps) > 1e-9
        if (abs(amps) <= 1e-9 && ((natural > 0 && dischargeLimit <= 1e-9) || (natural < 0 && chargeLimit <= 1e-9))) {
            source.enabled = false
        } else {
            command = if (amps == natural) emf else port.volts + amps * port.ohms
            source.u = command
            source.enabled = true
        }
    }

    override fun acceptsCandidate(): Boolean {
        if (!source.enabled) {
            if (candidateFault != "OVERVOLTAGE" && candidateFault != "REVERSE_POLARITY") return true
            val solved = source.subSystem ?: return false
            // Other converters can change their commands after this port's open-circuit probe.
            // Require the solved voltage with the cells isolated before latching a voltage fault.
            val volts = solved.pendingValue(terminalPositive) - solved.pendingValue(terminalNegative)
            if (!volts.isFinite()) return false
            val settledFault = voltageFault(volts)
            retryWithCell = settledFault.isEmpty()
            return settledFault == candidateFault
        }
        val solved = source.subSystem ?: return false
        if (!commandMatches(source.u, command)) return false
        if (retryWithCell) {
            val volts = solved.pendingValue(terminalPositive) - solved.pendingValue(terminalNegative)
            if (!volts.isFinite() || voltageFault(volts).isNotEmpty()) {
                retryWithCell = false
                return false
            }
        }
        val amps = -solved.pendingValue(source.currentState)
        return amps.isFinite() && amps >= -chargeLimit - 1e-8 && amps <= dischargeLimit + 1e-8 &&
            abs(amps * source.u) <= profile.power + 1e-5 &&
            amps * (emf - source.u) >= -1e-5
    }

    /** Commit only after the root solver accepts a step. The donor BMS retry window survives a save. */
    fun finishStep() {
        if (candidateFault.isNotEmpty()) {
            fault = candidateFault
            retryRemaining = mods.eln.sixnode.protection.BatteryManagementLogic.FAULT_RETRY
        }
    }

    override fun failClosed() {
        source.enabled = false
        candidateFault = "NON_CONVERGENT"
    }

    fun read(nbt: net.minecraft.nbt.CompoundTag) {
        retryRemaining = nbt.getDoubleOr("bmsRetry", 0.0).takeIf { it in 0.0..5.0 } ?: 0.0
        fault = nbt.getStringOr("bmsFault", "").takeIf {
            retryRemaining > 0.0 && it in setOf("OVERVOLTAGE", "REVERSE_POLARITY", "OVERCURRENT", "NON_CONVERGENT")
        }.orEmpty()
    }

    fun write(nbt: net.minecraft.nbt.CompoundTag) {
        nbt.putDouble("bmsRetry", retryRemaining)
        nbt.putString("bmsFault", fault)
    }

    override fun connectedSystems(): Set<SubSystem> = setOfNotNull(positive.subSystem)
    override fun trialSources() = listOf(source)
    override fun isolatesLoadOnFailure() = true
}
