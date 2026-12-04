// Includes the battery regressions from Electrical Age's 1.21.1 expansion, aac66a367484d6a838f48b823bd08ae30142146d. LGPL-3.0.
package mods.eln.transparentnode.battery

import mods.eln.sixnode.protection.BatteryManagementLogic
import net.minecraft.nbt.CompoundTag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*

class BatteryBankTest {
    private val dt = 0.05

    @Test
    fun batteryManagementCutsOffAndLetsAChargerThrough() {
        val b = BatteryManagementLogic().apply { nominalVoltage = 50.0; defaultCurrentLimit = 100.0 }
        b.step(dt, 50.0, 50.0, 10.0)
        assertTrue(b.closed)
        // Flat battery: the load is cut off.
        b.step(dt, 44.0, 44.0, 10.0)
        assertEquals(BatteryManagementLogic.State.LOW, b.state)
        b.step(dt, 44.0, 0.0, 0.0)
        assertTrue(!b.closed)
        // A charger on the load side: it closes and stays closed while charging.
        b.step(dt, 44.0, 52.0, 0.0)
        assertTrue(b.closed)
        b.step(dt, 46.0, 46.2, -5.0)
        assertTrue(b.closed)
        // The charger goes and the load draws again: open.
        b.step(dt, 45.5, 45.0, 3.0)
        assertTrue(!b.closed)
        // Charged back up.
        b.step(dt, 50.5, 0.0, 0.0)
        assertEquals(BatteryManagementLogic.State.NORMAL, b.state)
    }

    @Test
    fun batteryManagementStopsOverchargeAndOvercurrent() {
        val b = BatteryManagementLogic().apply { nominalVoltage = 50.0; defaultCurrentLimit = 20.0 }
        b.step(dt, 55.0, 55.0, -5.0)
        assertEquals(BatteryManagementLogic.State.HIGH, b.state)
        b.step(dt, 55.0, 56.0, -5.0)
        assertTrue(!b.closed)
        // A load may still draw.
        b.step(dt, 54.5, 53.0, 0.0)
        assertTrue(b.closed)
        val c = BatteryManagementLogic().apply { nominalVoltage = 50.0; defaultCurrentLimit = 20.0 }
        c.step(dt, 50.0, 50.0, 30.0)
        assertEquals(BatteryManagementLogic.State.FAULT, c.state)
        assertTrue(!c.closed)
        repeat((BatteryManagementLogic.FAULT_RETRY / dt).toInt() + 2) { c.step(dt, 50.0, 0.0, 0.0) }
        assertTrue(c.closed)
    }

    @Test
    fun chemistriesBehaveAsTheirCellsDo() {
        for (c in BatteryChemistry.entries) {
            // The voltage rises with the charge.
            var last = -1.0
            for (i in 0..12) {
                val v = c.voltageFunction.getValue(i / 10.0)
                assertTrue(v > last, "$c at ${i / 10.0}")
                last = v
            }
            assertEquals(1.0, c.resistanceFactor(25.0), 1e-9)
            assertTrue(c.resistanceFactor(-20.0) > 1.0)
            assertEquals(0.0, c.extraWear(20.0, 0.5, false), 1e-9)
            assertTrue(c.extraWear(45.0, 0.5, false) > 2.9)
        }
        // LiFePO4 is the flattest between 20 % and 90 %.
        fun swing(c: BatteryChemistry) = c.voltageFunction.getValue(0.9) - c.voltageFunction.getValue(0.2)
        assertTrue(BatteryChemistry.entries.all { swing(BatteryChemistry.LITHIUM_IRON_PHOSPHATE) <= swing(it) })
        // Only lithium-ion runs away, and only when hot.
        assertEquals(0.0, BatteryChemistry.LITHIUM_ION.runawayPower(60.0, 1000.0), 1e-9)
        assertTrue(BatteryChemistry.LITHIUM_ION.runawayPower(100.0, 1000.0) > 0)
        assertEquals(0.0, BatteryChemistry.LITHIUM_IRON_PHOSPHATE.runawayPower(150.0, 1000.0), 1e-9)
        // Lead-acid sulphates when left flat; lithium plates when charged in the cold.
        assertTrue(BatteryChemistry.LEAD_ACID.extraWear(20.0, 0.05, false) > 2)
        assertTrue(BatteryChemistry.LITHIUM_ION.extraWear(-5.0, 0.5, true) > 3)
        assertEquals(0.0, BatteryChemistry.NICKEL_CADMIUM.extraWear(-5.0, 0.5, true), 1e-9)
    }

    @Test
    fun integratedVoltageCurveAccountsForEveryJoule() {
        for (family in BatteryFamily.entries) {
            for (industrial in listOf(false, true)) {
                val profile = family.profile(industrial)
                val bank = BatteryBank(profile)
                for (i in 0..1000) {
                    val charge = i / 1000.0
                    assertEquals(charge, profile.chargeAt(profile.energyAt(charge)), 1e-10)
                }
                val input = bank.transfer(bank.capacity * 2)
                assertEquals(bank.capacity, input, 1e-8)
                assertEquals(input, bank.energy, 1e-8)
                assertEquals(-input, bank.transfer(-input * 2), 1e-8)
                assertEquals(0.0, bank.energy, 1e-8)
            }
        }
    }

    @Test
    fun wearAndVentingSurviveReload() {
        val profile = BatteryFamily.LITHIUM_ION.profile(false)
        val bank = BatteryBank(profile)
        bank.transfer(0.8 * bank.capacity)
        bank.wear(100.0, profile.ratedAmps, 60.0, 25.0)
        assertTrue(bank.life < 1.0)
        bank.vent(true)
        val reload = BatteryBank(profile)
        reload.read(CompoundTag().also(bank::write))
        assertEquals(bank.energy, reload.energy, 1e-9)
        assertEquals(bank.life, reload.life, 1e-9)
        assertTrue(reload.vented)
        assertFalse(reload.resetVenting(80.0))
        assertTrue(reload.resetVenting(60.0))
        assertFalse(reload.vented)
    }

    @Test
    fun donorVariantsUseTheSameRatedCapacityRelations() {
        val family = BatteryFamily.LEAD_ACID
        val standard = family.profile(false)
        val capacity = family.profile(false, BatteryVariant.CAPACITY)
        val current = family.profile(false, BatteryVariant.CURRENT)
        assertEquals(standard.energy * 2, capacity.energy, 1e-9)
        assertEquals(standard.energy / 2, current.energy, 1e-9)
        assertEquals(standard.power * 2, current.power, 1e-9)
        assertEquals(standard.voltage * 2, family.profile(false, BatteryVariant.VOLTAGE).voltage, 1e-9)
        assertEquals(400.0, family.profile(true, BatteryVariant.VOLTAGE).voltage, 1e-9)
    }

    @Test
    fun managementFaultKeepsItsRetryIntervalAcrossRestart() {
        val protection = BatteryManagementLogic().apply { defaultCurrentLimit = 20.0 }
        protection.step(dt, 50.0, 50.0, 30.0)
        val reload = BatteryManagementLogic().apply { defaultCurrentLimit = 20.0 }
        reload.readFromNBT(CompoundTag().also(protection::writeToNBT))
        repeat(10) { reload.step(dt, 50.0, 0.0, 0.0) }
        assertEquals(BatteryManagementLogic.State.FAULT, reload.state)
        assertFalse(reload.closed)
        repeat(100) { reload.step(dt, 50.0, 0.0, 0.0) }
        assertTrue(reload.closed)
    }
}
