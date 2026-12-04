package mods.eln.integration.cc

import com.mojang.authlib.GameProfile
import dan200.computercraft.api.peripheral.PeripheralCapability
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.gametest.cases.Ids
import mods.eln.item.Lockout
import mods.eln.sim.mna.component.VoltageSource
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.transparentnode.industrial.ScadaElement
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.AdvancedStorage
import mods.eln.transparentnode.battery.BatteryFamily
import mods.eln.transparentnode.renewable.ApsInverter
import mods.eln.transparentnode.renewable.SolarElement
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.PermissionSet
import net.minecraft.world.InteractionHand
import java.util.UUID

/** Runs only when the actual CC: Tweaked capability is present in the test runtime. */
object ComputerCraftCases {
    @JvmStatic fun addTo(cases: MutableList<TestCase>) {
        cases.add(Peripheral())
        cases.add(BatteryPeripheral())
        cases.add(InverterPeripheral())
        cases.add(BoardPeripheral())
    }

    private class BoardPeripheral : TestCase {
        private lateinit var board: mods.eln.utility.distribution.IndustrialBoardElement

        override fun id() = "aps05_cc_board_readings"
        override fun build(c: TestContext) {
            board = c.placeTransparent(mods.eln.utility.distribution.IndustrialBoardDescriptor.FIRST_ID + 3,
                c.at(3, 1, 1)) as mods.eln.utility.distribution.IndustrialBoardElement
        }

        override fun measure(c: TestContext) {
            val peripheral = c.level().getCapability(PeripheralCapability.get(), board.coordonate().pos(), Direction.UP)
                as? NodePeripheral
            requireNotNull(peripheral)
            val values = peripheral.run("getValues", emptyList(), 37) as Map<*, *>
            val contacts = values["contacts"] as? Map<*, *>
            c.check("ComputerCraft reads the board's four independent ways through the established peripheral",
                values["way_4_v"] == board.volts(4) && contacts?.size == 5 && contacts["Way 4"] == true,
                values.toString())
            c.check("direct access cannot switch the cabinet's ways without the powered authorized console",
                peripheral.run("getActions", emptyList(), 37) == emptyList<String>() &&
                    peripheral.run("call", listOf("setClosed", false), 37) == false && board.closed(4), "")
        }
    }

    private class InverterPeripheral : TestCase {
        private lateinit var inverter: SolarElement
        override fun id() = "aps04_cc_inverter_telemetry"
        override fun build(c: TestContext) {
            inverter = c.placeTransparent(ApsInverter.OFF_GRID_230.lookup,c.at(3,1,1)) as SolarElement
        }
        override fun measure(c: TestContext) {
            val peripheral=c.level().getCapability(PeripheralCapability.get(),inverter.coordonate().pos(),Direction.UP) as? NodePeripheral
            requireNotNull(peripheral)
            val values=peripheral.run("getValues", emptyList(),37) as Map<*, *>
            c.check("ComputerCraft reads actual inverter power, state and contact",
                values["power_w"]==inverter.unit.outputWatts && values["voltage_v"]==inverter.unit.output.u &&
                    (values["contacts"] as? Map<*, *>)?.get("Inverter")==true,values.toString())
            c.check("direct computer cannot switch the installed inverter",
                peripheral.run("call",listOf("setClosed",false),37)==false && inverter.unit.enabled,"")
        }
    }

    private class BatteryPeripheral : TestCase {
        private lateinit var battery: AdvancedBatteryElement
        override fun id() = "aps03_battery_computercraft_telemetry"
        override fun build(c: TestContext) {
            battery = c.placeTransparent(AdvancedStorage.batteryId(BatteryFamily.LIFEPO4), c.at(2, 1, 1)) as AdvancedBatteryElement
            battery.bank.transfer(battery.bank.capacity / 2)
        }

        override fun measure(c: TestContext) {
            val peripheral = c.level().getCapability(PeripheralCapability.get(), battery.coordonate().pos(), Direction.UP) as? NodePeripheral
            c.check("battery registers the existing CC: Tweaked peripheral", peripheral?.type == "eln", "")
            requireNotNull(peripheral)
            val values = peripheral.run("getValues", emptyList(), 37) as Map<*, *>
            c.check("Lua readings use live cell state and the native battery contact",
                values["stored_energy_j"] == battery.bank.energy && values["state_of_charge"] == battery.bank.charge &&
                    values["temperature_c"] == battery.temperature &&
                    (values["contacts"] as? Map<*, *>)?.get("Battery") == true, values.toString())
            c.check("the directly attached computer cannot switch a battery",
                peripheral.run("call", listOf("setClosed", false), 37) == false && battery.enabled, "")
        }
    }

    private class Peripheral : TestCase {
        private lateinit var console: ScadaElement
        private lateinit var relay: OvercurrentRelayElement
        private lateinit var supply: VoltageSource
        override fun id() = "aps02_cc_tweaked_capability_and_authorized_control"

        override fun build(c: TestContext) {
            console = c.placeTransparent(Ids.transparent("Grid Control Console"), c.at(1, 1, 1)) as ScadaElement
            relay = c.placeSix(5120, c.at(4, 1, 1)) as OvercurrentRelayElement
            supply = VoltageSource("CC supply", console.unit.input, null).setU(120.0)
            Eln.simulator.addElectricalComponent(supply)
            val at = relay.coordonate.pos()
            check(console.unit.bind(doubleArrayOf(at.x.toDouble(), at.y.toDouble(), at.z.toDouble(), relay.slot + 1.0)))
        }

        override fun measure(c: TestContext) {
            try {
                val level = c.level()
                val consoleAt = console.coordonate().pos()
                val computer = level.getCapability(PeripheralCapability.get(), consoleAt, Direction.UP) as? NodePeripheral
                val meter = level.getCapability(PeripheralCapability.get(), relay.coordonate.pos(), Direction.UP) as? NodePeripheral
                c.check("confirmed CC: Tweaked capability on the console and the native mounted part",
                    computer?.type == "eln" && meter?.type == "eln", "")
                requireNotNull(computer)
                requireNotNull(meter)
                val values = meter.run("getValues", emptyList(), 37) as Map<*, *>
                c.check("the donor method returns native typed readings", values["state"] == "open" &&
                    values["pickup_a"] == relay.logic.effectivePickup, values.toString())
                c.check("direct peripheral switching and ungranted computers are refused",
                    meter.run("call", listOf("setClosed", true), 37) == false &&
                        computer.run("call", listOf("setClosed", true), 37) == false && !relay.contact.closed, "")

                val owner = object : ServerPlayer(level.server, level,
                    GameProfile(UUID.randomUUID(), "cc-test-operator"), ClientInformation.createDefault()) {
                    override fun permissions() = PermissionSet.ALL_PERMISSIONS
                    override fun sendOverlayMessage(message: net.minecraft.network.chat.Component) {}
                }
                owner.snapTo(consoleAt.x + .5, consoleAt.y.toDouble(), consoleAt.z + 1.5, 0f, 0f)
                c.check("local operator grants a single computer the bound contact",
                    console.automation.grant(owner, 37) && computer.run("getActions", emptyList(), 37) == listOf("setClosed") &&
                        computer.run("getActions", emptyList(), 38) == emptyList<String>(), "")
                c.check("wrong ID or absent grant owner cannot switch",
                    !console.automation.commandAs(owner, 38, true) && !console.automation.command(37, true), "")
                c.check("authorized computer action follows the powered console",
                    console.automation.commandAs(owner, 37, true) && relay.contact.closed, "")
                owner.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("Lockout Padlock", 1))
                Lockout.tryUse(relay, relay.coordonate, owner)
                c.check("computer commands honor the local lock", !console.automation.commandAs(owner, 37, true) &&
                    !relay.contact.closed, "")

                val saved = CompoundTag().also(console::writeToNBT)
                c.check("authorization persists with the console, outside its portable item",
                    saved.contains("scadaAutomation") && !console.itemStackNBT.contains("scadaAutomation"), "")
                c.check("revocation immediately disables commands",
                    console.automation.revoke(owner) && !console.automation.commandAs(owner, 37, true), "")
            } finally {
                Eln.simulator.removeElectricalComponent(supply)
                supply.breakConnection()
            }
        }
    }
}
