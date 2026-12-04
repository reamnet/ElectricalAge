package mods.eln.transparentnode.renewable

import mods.eln.Eln
import mods.eln.i18n.I18N
import kotlin.math.max

/** Donor inverter variants on qualified native voltage classes. */
enum class ApsInverter(
    val title: String, val subId: Int, val voltage: Double, val rating: Double, val pvAmps: Double,
    val model: String, val gridTie: Boolean, val batteryVoltage: Double = 0.0, val wall: Boolean = false
) {
    GRID_TIE_230("230 V Grid-Tie Solar Inverter", 7, 230.0, 4000.0, 20.0, "solarinverter", true),
    GRID_TIE_400("400 V Grid-Tie Solar Inverter", 8, 400.0, 10000.0, 32.0, "solarinverter", true),
    OFF_GRID_230("230 V Off-Grid Solar Inverter", 9, 230.0, 4000.0, 20.0, "solarinverteroffgrid", false),
    CENTRAL("Central Solar Inverter", 2, 3200.0, 24000.0, 64.0, "centralinverter", true),
    HYBRID_230("230 V Hybrid Inverter", 0, 230.0, 6000.0, 24.0, "hybridinverter", false, 48.0),
    HYBRID_400("400 V Hybrid Inverter", 1, 400.0, 15000.0, 48.0, "hybridinverterlarge", false, 400.0),
    WALL_HYBRID_230("230 V Wall Hybrid Inverter", 3, 230.0, 6000.0, 24.0, "wallinverter", false, 48.0, true),
    WALL_HYBRID_400("400 V Wall Hybrid Inverter", 4, 400.0, 15000.0, 48.0, "wallinverterlarge", false, 400.0, true);

    val lookup get() = (73 shl 6) + subId
    val managed get() = batteryVoltage > 0
    val batteryChargeVolts get() = if (batteryVoltage == 400.0) 452.0 else 57.6
    val batteryMaxVolts get() = if (batteryVoltage == 400.0) 464.0 else 58.4
    val batteryMinVolts get() = if (batteryVoltage == 400.0) 300.0 else 37.0
    val maxBatteryAmps get() = if (batteryVoltage == 400.0) 25.0 else 45.0
    val outputAmps get() = rating / voltage

    companion object {
        @JvmStatic fun register() {
            for (profile in entries) {
                Eln.transparentNodeItem.addDescriptor(profile.lookup, RenewableDescriptor(
                    I18N.TR_NAME(I18N.Type.NONE, profile.title),
                    if (profile.managed) RenewableKind.HYBRID else RenewableKind.MPPT, profile.wall, profile
                ))
            }
        }
    }
}

/** Voltage-watt and reconnect constants from donor PowerInverter.kt, LGPL v3. */
internal object InverterGridControl {
    const val RECONNECT_TIME = 5.0
    const val PUSH = 1.04
    private const val VOLT_WATT_START = 1.02
    private const val VOLT_WATT_END = 1.08

    fun gridVoltage(volts: Double, nominal: Double) = volts / nominal in .85..1.1
    fun exportedFraction(volts: Double, nominal: Double) =
        ((VOLT_WATT_END - volts / nominal) / (VOLT_WATT_END - VOLT_WATT_START)).coerceIn(0.0, 1.0)

    fun outputCeiling(volts: Double, nominal: Double) = max(nominal * PUSH, minOf(volts * 1.002, nominal * VOLT_WATT_END))
}
