package mods.eln.transparentnode.battery

import mods.eln.misc.Utils
import mods.eln.node.DeviceTelemetry
import java.io.DataInputStream
import java.io.DataOutputStream

/** One server sample serves the device display, SCADA, Console and ComputerCraft. */
data class BatteryReadout(
    val batteries: Int = 0,
    val charge: Double = 0.0,
    val energy: Double = 0.0,
    val capacity: Double = 0.0,
    val watts: Double = 0.0,
    val celsius: Double = 0.0,
    val life: Double = 0.0,
    val volts: Double = 0.0,
    val amps: Double = 0.0,
    val state: String = "NO_BANK",
    val alarm: Boolean = false,
    val enabled: Boolean = false,
    val runtime: Double = 0.0,
    val coulombs: Double = 0.0,
    val usableEnergy: Double = 0.0,
    val cellPower: Double = 0.0,
    val chargePower: Double = (-watts).coerceAtLeast(0.0),
    val dischargePower: Double = watts.coerceAtLeast(0.0)
) {
    fun telemetry(name: String): DeviceTelemetry {
        val readings = linkedMapOf("voltage_v" to volts, "current_a" to amps)
        if (batteries > 0) readings.putAll(linkedMapOf(
            "state_of_charge" to charge,
            "stored_energy_j" to energy,
            "capacity_j" to capacity,
            "charging_power_w" to chargePower,
            "discharging_power_w" to dischargePower,
            "temperature_c" to celsius,
            "remaining_seconds" to runtime,
            "life" to life,
            "batteries" to batteries.toDouble()
        ))
        return DeviceTelemetry(name, readings, state, alarm)
    }

    fun lines(): Map<String, String> = linkedMapOf<String, String>().apply {
        put("Status", state.replace('_', ' '))
        if (batteries > 0) {
            put("State of charge", Utils.plotPercent(charge).trim())
            put("Stored energy", "${Utils.plotEnergy(energy).trim()} / ${Utils.plotEnergy(capacity).trim()}")
            put("Charging", Utils.plotPower(chargePower).trim())
            put("Discharging", Utils.plotPower(dischargePower).trim())
            put("Battery temperature", Utils.plotValue(celsius, " °C").trim())
            put("Remaining runtime", if (runtime > 0) Utils.plotTime("", runtime).trim() else "—")
            put("Service life", Utils.plotPercent(life).trim())
            put("Batteries", batteries.toString())
        }
        put("Voltage", Utils.plotVolt(volts).trim())
        put("Current", Utils.plotAmpere(amps).trim())
    }

    fun write(out: DataOutputStream) {
        out.writeShort(batteries)
        for (value in doubleArrayOf(charge, energy, capacity, watts, celsius, life, volts, amps, runtime, chargePower, dischargePower))
            out.writeDouble(value)
        out.writeUTF(state)
        out.writeBoolean(alarm)
        out.writeBoolean(enabled)
    }

    companion object {
        fun read(input: DataInputStream): BatteryReadout {
            val count = input.readUnsignedShort()
            val data = DoubleArray(11) { input.readDouble().takeIf(Double::isFinite) ?: 0.0 }
            return BatteryReadout(count, data[0], data[1], data[2], data[3], data[4], data[5],
                data[6], data[7], input.readUTF(), input.readBoolean(), input.readBoolean(), data[8],
                chargePower = data[9], dischargePower = data[10])
        }
    }
}
