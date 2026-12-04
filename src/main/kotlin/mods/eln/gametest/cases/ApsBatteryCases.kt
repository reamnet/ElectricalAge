package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.item.GridMap
import mods.eln.item.Lockout
import mods.eln.item.ThermalCamera
import mods.eln.node.NodeMenus
import mods.eln.sim.ElectricalConnection
import mods.eln.sim.IProcess
import mods.eln.sim.mna.component.Component
import mods.eln.sim.mna.component.Resistor
import mods.eln.sim.mna.component.SwitchableVoltageSource
import mods.eln.sixnode.scada.DeviceRef
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.AdvancedStorage
import mods.eln.transparentnode.battery.BatteryFamily
import mods.eln.transparentnode.battery.BatteryInstrumentElement
import mods.eln.transparentnode.fan.FanElement
import mods.eln.transparentnode.standby.AtsElement
import mods.eln.transparentnode.standby.TransferFeed
import mods.eln.transparentnode.standby.TransferMode
import mods.eln.transparentnode.ups.UpsElement
import mods.eln.transparentnode.ups.upsBattery
import mods.eln.utility.modular.BusbarElement
import mods.eln.utility.modular.Busbars
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import java.util.UUID
import kotlin.math.abs

object ApsBatteryCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(Energy(), Protection(), VoltageProtection(), Industrial(), Instruments(), Backup(), Cooling())

    private abstract class Fixture : TestCase {
        private val components = mutableListOf<Component>()
        private val processes = mutableListOf<IProcess>()
        override fun width() = 24
        override fun depth() = 24
        override fun height() = 12
        override fun floorDepth() = depth()

        protected fun battery(c: TestContext, family: BatteryFamily, x: Int, z: Int, container: Boolean = false) =
            c.placeByPlayer(if (container) AdvancedStorage.containerId(family) else AdvancedStorage.batteryId(family),
                c.at(x, 1, z), 270f) as AdvancedBatteryElement

        protected fun <T : Component> install(part: T): T {
            Eln.simulator.addElectricalComponent(part)
            components.add(part)
            return part
        }

        protected fun meter(process: IProcess) {
            Eln.simulator.addElectricalProcess(process)
            processes.add(process)
        }

        protected fun remove(part: Component) {
            if (!components.remove(part)) return
            Eln.simulator.removeElectricalComponent(part)
            part.breakConnection()
        }

        final override fun measure(c: TestContext) {
            try { verify(c) } finally {
                processes.forEach(Eln.simulator::removeElectricalProcess)
                components.toList().asReversed().forEach(::remove)
            }
        }

        protected abstract fun verify(c: TestContext)
    }

    private class VoltageProtection : Fixture() {
        override fun id() = "aps03_battery_voltage_protection"
        private lateinit var high: AdvancedBatteryElement
        private lateinit var reverse: AdvancedBatteryElement

        override fun build(c: TestContext) {
            high = battery(c, BatteryFamily.LIFEPO4, 4, 5)
            reverse = battery(c, BatteryFamily.LIFEPO4, 9, 5)
            install(SwitchableVoltageSource("charger above the battery rating").apply {
                connectTo(high.plus, high.minus)
                u = 62.0
                enabled = true
            })
            install(SwitchableVoltageSource("reversed charger").apply {
                connectTo(reverse.plus, reverse.minus)
                u = -8.0
                enabled = true
            })
        }

        override fun verify(c: TestContext) {
            c.check("true overvoltage isolates the bank without accepting charge",
                high.fault == "OVERVOLTAGE" && high.bank.energy == 0.0, high.readings().toString())
            c.check("true reverse polarity isolates the bank without accepting charge",
                reverse.fault == "REVERSE_POLARITY" && reverse.bank.energy == 0.0, reverse.readings().toString())
        }
    }

    private class Energy : Fixture() {
        override fun id() = "aps03_battery_accepted_work_and_parallel_banks"
        override fun ticks() = 130
        private lateinit var a: AdvancedBatteryElement
        private lateinit var b: AdvancedBatteryElement
        private lateinit var charger: SwitchableVoltageSource
        private lateinit var load: Resistor
        private var input = 0.0
        private var output = 0.0
        private var charged = 0.0
        private var peak = 0.0
        private var parallel = false

        override fun build(c: TestContext) {
            a = battery(c, BatteryFamily.NICKEL_CADMIUM, 4, 5)
            b = battery(c, BatteryFamily.NICKEL_CADMIUM, 9, 5)
            charger = install(SwitchableVoltageSource("test charger").apply { connectTo(a.plus, a.minus); u = 52.0; enabled = true })
            load = install(Resistor(a.plus, a.minus).setR(1e10))
            install(ElectricalConnection(a.plus, b.plus))
            install(ElectricalConnection(a.minus, b.minus))
            meter(IProcess { dt ->
                input += charger.p.coerceAtLeast(0.0) * dt
                output += load.p * dt
                peak = maxOf(peak, abs(a.terminalWatts), abs(b.terminalWatts))
                if (!charger.enabled && a.terminalWatts > 1 && b.terminalWatts > 1) parallel = true
            })
            c.after(65) {
                charged = a.bank.energy + b.bank.energy
                c.check("two initially empty packs accept work without creating energy",
                    charged > 200 && input > charged && peak <= 500.001, "stored=$charged input=$input peak=$peak")
                // The first part measures the genuine flat-cell recovery. Set up a separate steady partial charge for discharge.
                a.bank.transfer(.45 * a.bank.capacity - a.bank.energy)
                b.bank.transfer(.45 * b.bank.capacity - b.bank.energy)
                charged = a.bank.energy + b.bank.energy
                input = 0.0
                output = 0.0
                charger.enabled = false
                load.r = 6.0
            }
        }

        override fun verify(c: TestContext) {
            val spent = charged - a.bank.energy - b.bank.energy
            c.check("both native packs serve the same finite load with accounted losses", parallel && output > 400 &&
                spent >= output && spent <= output * 1.25, "both=$parallel spent=$spent load=$output")
        }
    }

    private class Protection : Fixture() {
        override fun id() = "aps03_battery_protection_and_restart"
        override fun ticks() = 185
        private lateinit var cell: AdvancedBatteryElement
        private lateinit var supply: SwitchableVoltageSource

        override fun build(c: TestContext) {
            cell = battery(c, BatteryFamily.LITHIUM_ION, 4, 5)
            supply = install(SwitchableVoltageSource("test charger").apply { connectTo(cell.plus, cell.minus); u = 55.0 })
            val load = install(Resistor(cell.plus, cell.minus).setR(3.0))
            cell.bank.transfer(.99 * cell.bank.capacity)
            load.r = .01
            c.after(6) {
                c.check("a true short is interrupted and cannot be re-enabled through SCADA",
                    cell.fault == "OVERCURRENT" && abs(cell.terminalWatts) < 0.1 && !cell.setRemoteClosed(true),
                    cell.readings().toString())
                val copy = AdvancedBatteryElement(cell.node, cell.descriptor)
                copy.readFromNBT(CompoundTag().also(cell::writeToNBT))
                c.check("charge, temperature and fault survive the native NBT path",
                    copy.bank.energy == cell.bank.energy && abs(copy.temperature - cell.temperature) < .001 &&
                        copy.fault == "OVERCURRENT", copy.readings().toString())
                load.r = 1e10
            }
            c.after(113) {
                c.check("cleared short recovers after the saved retry delay", cell.fault.isEmpty(), cell.fault)
                cell.bank.transfer(cell.bank.capacity)
                supply.enabled = true
            }
            c.after(134) {
                c.check("managed full battery never stores beyond capacity or sinks meaningful charge",
                    cell.bank.energy <= cell.bank.capacity && cell.bank.charge > .9999 &&
                        abs(cell.terminalWatts) < .05, cell.readings().toString())
                supply.enabled = false
                cell.thermal.Tc = 64.0
            }
            c.after(138) {
                c.check("overtemperature opens battery and publishes real alarm and heat",
                    cell.hot && cell.fault == "OVER_TEMPERATURE" && !cell.setRemoteClosed(true) &&
                        ThermalCamera.hottest(cell.node)!! > 80.0, cell.readings().toString())
                cell.thermal.Tc = 112.0
            }
            c.after(142) {
                c.check("hot cells latch the donor vent response without destroying their block",
                    cell.bank.vented && c.nodeAt(cell.coordonate().pos()) === cell.node && !cell.isBurnt, cell.state)
                cell.thermal.Tc = 2.0
            }
        }

        override fun verify(c: TestContext) {
            c.check("cooling alone does not clear a vented battery", cell.bank.vented && cell.fault == "VENTED", cell.state)
        }
    }

    private class Industrial : Fixture() {
        override fun id() = "aps03_container_native_busbar_and_paid_awg"
        override fun ticks() = 35
        private lateinit var bank: AdvancedBatteryElement
        private lateinit var bar: BusbarElement
        private lateinit var load: Resistor
        private var previous = 0.0

        override fun build(c: TestContext) {
            bank = battery(c, BatteryFamily.LIFEPO4, 8, 8, true)
            val position = bank.coordonate().pos()
            val plusAt = position.relative(bank.front.left().toEnumFacing())
            val minusDirection = bank.front.right().toEnumFacing()
            val minusAt = position.relative(minusDirection)
            bar = c.placeTransparent(Busbars.FIRST_ID, plusAt) as BusbarElement
            val wire = mods.eln.sixnode.electricalcable.UtilityCables.all.first {
                it.sizeLabel == "8 AWG" && it.insulationVoltageRating == 600.0 && it.insulated
            }
            val spool = wire.newItemStack().also { wire.setRemainingLengthMeters(it, 8.0) }
            val ends = if (minusDirection.axis == net.minecraft.core.Direction.Axis.X) intArrayOf(0, 8, 16, 8)
                else intArrayOf(8, 0, 8, 16)
            val result = mods.eln.node.voxel.AwgCablePart.place(c.level(), minusAt, ends[0], ends[1], ends[2], ends[3], spool)
            c.check("official AWG placement pays for one return segment", result == null &&
                wire.getRemainingLengthMeters(spool) == 7.0, "$result")
            val node = requireNotNull(c.voxelAt(minusAt))
            var returnLoad: mods.eln.sim.ElectricalLoad? = null
            node.liveLinksForDiff { link ->
                if (link[3] == "AWG run") returnLoad = link[if (minusDirection.stepX + minusDirection.stepZ > 0) 2 else 1]
                    as mods.eln.sim.ElectricalLoad
            }
            requireNotNull(returnLoad)
            load = install(Resistor(bar.load, returnLoad).setR(25.0))
            bank.bank.transfer(.7 * bank.bank.capacity)
            previous = bank.bank.energy
            val ghost = bank.descriptor.getGhostGroup(bank.front)
            c.check("eight-block donor container footprint has seven physical ghost cells",
                ghost.size() == 7 && ghost.positions(bank.coordonate()).all {
                    c.level().getBlockState(it).`is`(Eln.ghostBlock) && !c.level().getBlockState(it).getCollisionShape(c.level(), it).isEmpty
                }, ghost.size().toString())
        }

        override fun verify(c: TestContext) {
            c.check("charge passes through a native rigid busbar and paid voxel conductor",
                load.p > 4_000 && bank.bank.energy < previous && bank.terminalWatts <= 9000.001,
                "load=${load.p} battery=${bank.readings()}")
        }
    }

    private class Backup : Fixture() {
        override fun id() = "aps03_container_supplies_native_ats_and_ups"
        override fun ticks() = 110
        private lateinit var bank: AdvancedBatteryElement
        private lateinit var ats: AtsElement
        private lateinit var ups: UpsElement
        private lateinit var load: Resistor
        private var before = 0.0

        override fun build(c: TestContext) {
            bank = battery(c, BatteryFamily.LIFEPO4, 5, 4, true)
            bank.grounded = true
            bank.onGroundedChangedByClient()
            bank.bank.transfer(bank.bank.capacity * .7)
            before = bank.bank.energy
            ats = c.placeTransparent(7942, c.at(6, 1, 9)) as AtsElement
            ups = c.placeTransparent(7947, c.at(11, 1, 10)) as UpsElement
            ats.unit.setVoltage(400.0)
            ats.unit.setMode(TransferMode.BACKUP)
            install(ElectricalConnection(bank.plus, ats.unit.backup))
            install(ElectricalConnection(ats.unit.output, ups.unit.primary))
            repeat(24) { i ->
                val cell = Eln.findItemStack("UPS LiFePO4 Battery Cell", 1)
                val type = requireNotNull(upsBattery(cell))
                type.setEnergy(cell, type.getEnergyMax(cell))
                ups.inventory.setItem(i, cell)
            }
            load = install(Resistor(ups.unit.secondary, null).setR(60.0))
        }

        override fun verify(c: TestContext) {
            c.check("existing ATS transfers the 400 V source into the programmable UPS's input stage",
                ats.unit.control.selected == TransferFeed.GENERATOR && ups.unit.inputWatts > 1.0 &&
                    bank.bank.energy < before && bank.fault.isEmpty(),
                "ats=${ats.unit.status} ups=${ups.unit.status} load=${load.p} battery=${bank.readings()}")
        }
    }

    private class Instruments : Fixture() {
        override fun id() = "aps03_shunt_telemetry_and_menu_authorization"
        override fun ticks() = 32
        private lateinit var cell: AdvancedBatteryElement
        private lateinit var shunt: BatteryInstrumentElement
        private lateinit var loadLink: ElectricalConnection
        private lateinit var load: Resistor

        override fun build(c: TestContext) {
            cell = battery(c, BatteryFamily.LEAD_ACID, 4, 6)
            cell.bank.transfer(.55 * cell.bank.capacity)
            cell.label = "Station Bank"
            shunt = c.placeSix(AdvancedStorage.SHUNT_ID, c.at(8, 1, 6)) as BatteryInstrumentElement
            val bms = c.placeSix(AdvancedStorage.MANAGEMENT_ID, c.at(10, 1, 6)) as BatteryInstrumentElement
            loadLink = install(ElectricalConnection(cell.plus, shunt.batteryLoad))
            load = install(Resistor(shunt.loadLoad, cell.minus).setR(9.0))
            val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "battery-operator"))
            player.setGameMode(GameType.SURVIVAL)
            val at = cell.coordonate().pos()
            player.snapTo(at.x + .5, at.y.toDouble(), at.z + 1.5, 0f, 0f)
            cell.networkUnserialize(c.stream { it.writeByte(80) }, player)
            c.check("packet without active equipment menu cannot isolate battery", cell.enabled, "")
            player.containerMenu = requireNotNull(NodeMenus.menu(17, player, cell.node, -1))
            cell.networkUnserialize(c.stream { it.writeByte(80) }, player)
            c.check("native admitted menu isolates battery", !cell.enabled, "")
            cell.networkUnserialize(c.stream { it.writeByte(80) }, player)
            c.check("native SCADA can identify the named installed contact",
                ScadaDevices.contacts(cell).single().closed && DeviceRef.of(cell)?.element(c.level()) === cell, "")
            player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("Lockout Padlock", 1))
            Lockout.tryUse(cell, cell.coordonate(), player)
            c.check("a worker padlock prevents both the menu and the shared remote control from closing",
                !cell.setRemoteClosed(true) && cell.telemetry().alarm && !cell.enabled, "")
            Lockout.tryUse(cell, cell.coordonate(), player)
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
            c.check("unlocking permits a fresh intentional enable", cell.setRemoteClosed(true), "")
            c.check("storage devices appear in the permitted Grid Map survey", GridMap.sample(player, c.level()).points.any {
                it.name == "Station Bank" && it.kind == GridMap.Kind.STORAGE
            }, "")
            val bmsAt = bms.coordonate.pos()
            player.snapTo(bmsAt.x + .5, bmsAt.y.toDouble(), bmsAt.z + 1.5, 0f, 0f)
            bms.networkUnserialize(c.stream { it.writeByte(81) }, player)
            c.check("battery menu cannot configure a different installed device", bms.logic.effectiveCurrentLimit == 20.0, "")
            player.containerMenu = requireNotNull(NodeMenus.menu(18, player, bms.sixNode, bms.slot))
            bms.networkUnserialize(c.stream { it.writeByte(81) }, player)
            c.check("BMS menu applies a bounded rating", bms.logic.effectiveCurrentLimit == 40.0, "")
            player.containerMenu = player.inventoryMenu
            c.after(16) {
                val sample = shunt.readings()
                c.check("shunt reads real charge, power, current, temperature and remaining time",
                    sample.batteries == 1 && abs(sample.charge - cell.bank.charge) < .002 &&
                        abs(sample.amps - cell.readings().amps) < .001 && sample.runtime > 0.0 &&
                        sample.dischargePower > load.p && sample.celsius > 0 && sample.energy > 0, sample.toString())
                c.check("SCADA uses the same battery and shunt authority",
                    ScadaDevices.info(cell).any { it.contains("State of charge") } &&
                        shunt.telemetry().readings["stored_energy_j"] == sample.energy, "")
                remove(loadLink)
            }
        }

        override fun verify(c: TestContext) {
            c.check("unwired shunt clears the bank and omits stale stored energy",
                shunt.readings().batteries == 0 && "stored_energy_j" !in shunt.telemetry().readings, "")
        }
    }

    private class Cooling : Fixture() {
        override fun id() = "aps03_battery_native_cooling"
        override fun ticks() = 84
        private lateinit var cell: AdvancedBatteryElement
        private var standing = 0.0
        private var fanOnly = 0.0
        private var withIce = 0.0

        override fun build(c: TestContext) {
            cell = battery(c, BatteryFamily.LITHIUM_ION, 8, 8)
            val fan = c.placeTransparent(7965, c.at(6, 1, 8)) as FanElement
            fan.front = mods.eln.misc.Direction.XP
            val supply = install(SwitchableVoltageSource("fan supply").apply {
                connectTo(fan.load, null); u = 120.0; enabled = true
            })
            standing = cell.thermal.Rp
            c.after(27) {
                fanOnly = cell.thermal.Rp
                c.check("powered aligned fan improves passive cooling", fanOnly < standing && fan.rotor.speed > 0,
                    "still=$standing fan=$fanOnly speed=${fan.rotor.speed}")
                c.level().setBlock(c.at(8, 1, 9), Blocks.BLUE_ICE.defaultBlockState(), 3)
            }
            c.after(54) {
                withIce = cell.thermal.Rp
                c.check("donor blue-ice cooling adds to airflow", withIce < fanOnly / 2,
                    "fan=$fanOnly combined=$withIce")
                c.level().setBlock(c.at(7, 1, 8), Blocks.STONE.defaultBlockState(), 3)
                supply.enabled = false
            }
        }

        override fun verify(c: TestContext) {
            c.check("stopping the fan leaves only the surrounding cooling",
                cell.thermal.Rp > withIce && abs(cell.thermal.Rp - standing / 5) < .001,
                "cooled=${cell.thermal.Rp} expected=${standing / 5}")
        }
    }
}
