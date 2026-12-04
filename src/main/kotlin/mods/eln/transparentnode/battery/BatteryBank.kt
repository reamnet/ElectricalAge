package mods.eln.transparentnode.battery

import net.minecraft.nbt.CompoundTag

/** Donor standard ratings and specializations, with a separate power cap for the native industrial bus. */
enum class BatteryFamily(
    val title: String, val key: String, val chemistry: BatteryChemistry, val watts: Double, val ratedSeconds: Double,
    val efficiency: Double, val lifeFactor: Double, val warmLimit: Double, val bankWatts: Double
) {
    LEAD_ACID("Lead-Acid", "lead_acid", BatteryChemistry.LEAD_ACID, 375.0, 576.0, 0.90, 1.5, 60.0, 4500.0),
    NICKEL_CADMIUM("Nickel-Cadmium", "nickel_cadmium", BatteryChemistry.NICKEL_CADMIUM, 500.0, 321.6, 0.93, 4.0, 70.0, 8000.0),
    LITHIUM_ION("Lithium-Ion", "lithium_ion", BatteryChemistry.LITHIUM_ION, 500.0, 828.0, 0.97, 2.0, 130.0, 6000.0),
    LIFEPO4("LiFePO4", "lifepo4", BatteryChemistry.LITHIUM_IRON_PHOSPHATE, 750.0, 480.0, 0.97, 6.0, 90.0, 9000.0);

    fun profile(industrial: Boolean, variant: BatteryVariant = BatteryVariant.STANDARD, capacityFactor: Double = 1.0) =
        BatteryProfile(this, industrial, variant, capacityFactor)
}

class BatteryProfile(
    val family: BatteryFamily,
    val industrial: Boolean,
    val variant: BatteryVariant,
    capacityFactor: Double
) {
    val chemistry get() = family.chemistry
    val voltage = if (industrial) 400.0 else 48.0 * variant.voltage
    val power = (if (industrial) family.bankWatts else family.watts) * variant.power
    val energy = family.watts * family.ratedSeconds * variant.power * variant.time * capacityFactor *
        (if (industrial) 27 * 1.1 else 1.0)
    val ratedAmps = power / voltage
    val resistance = power * (1 - family.efficiency) / (ratedAmps * ratedAmps)
    val tripTemperature = minOf(family.warmLimit, chemistry.runawayTemperature ?: family.warmLimit)
    val cooling = if (industrial) 6.0 else 1.0
    private val fullIntegral = chemistry.voltageIntegral(1.0)
    val nominalCoulombs = energy / (voltage * fullIntegral)

    fun voltageAt(charge: Double): Double = chemistry.voltageFunction.getValue(charge) * voltage
    fun energyAt(charge: Double): Double = energy * chemistry.voltageIntegral(charge) / fullIntegral
    fun chargeAt(joules: Double): Double = chemistry.chargeAtIntegral(fullIntegral * joules / energy)
}

/** Charge and wear use the donor chemistry. Only accepted electrical work is stored or supplied. */
class BatteryBank(val profile: BatteryProfile) {
    var charge = 0.0
        private set
    var life = 1.0
        private set
    var vented = false
        private set
    val capacity get() = profile.energy * life
    val energy get() = profile.energyAt(charge) * life
    val voltage get() = profile.voltageAt(charge)
    val dischargeReserve get() = profile.energyAt(0.08) * life

    /** Positive work charges the cells. Return the signed work accepted by the cells. */
    fun transfer(joules: Double): Double {
        if (!joules.isFinite() || joules == 0.0) return 0.0
        val before = energy
        val after = (before + joules).coerceIn(0.0, capacity)
        charge = profile.chargeAt(after / life)
        return after - before
    }

    /** Donor squared-current aging with its extra chemistry wear and the destination life factor. */
    fun wear(seconds: Double, amps: Double, celsius: Double, agingFactor: Double) {
        if (!profile.variant.wears || agingFactor <= 0 || !amps.isFinite()) return
        val use = amps / profile.ratedAmps
        val extra = profile.chemistry.extraWear(celsius, charge, use < -0.01)
        val halfLife = mods.eln.Eln.stdBatteryHalfLife * profile.family.lifeFactor * profile.variant.life
        life = (life - (1 + extra) * use * use * 0.5 / halfLife * seconds / agingFactor).coerceAtLeast(0.1)
    }

    fun vent(aging: Boolean) {
        if (vented) return
        vented = true
        if (aging && profile.variant.wears) life = (life * 0.95).coerceAtLeast(0.1)
    }

    fun resetVenting(celsius: Double): Boolean {
        if (celsius > profile.tripTemperature - 10.0) return false
        vented = false
        return true
    }

    fun read(nbt: CompoundTag) {
        charge = nbt.getDoubleOr("charge", 0.0).takeIf(Double::isFinite)?.coerceIn(0.0, 1.0) ?: 0.0
        life = nbt.getDoubleOr("life", 1.0).takeIf(Double::isFinite)?.coerceIn(0.1, 1.0) ?: 1.0
        vented = nbt.getBooleanOr("vented", false)
    }

    fun write(nbt: CompoundTag) {
        nbt.putDouble("charge", charge)
        nbt.putDouble("life", life)
        nbt.putBoolean("vented", vented)
    }
}
