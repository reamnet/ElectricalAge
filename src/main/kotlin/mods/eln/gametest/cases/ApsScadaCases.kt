package mods.eln.gametest.cases

import com.mojang.authlib.GameProfile
import mods.eln.Eln
import mods.eln.gametest.TestCase
import mods.eln.gametest.TestContext
import mods.eln.gui.ElnNodeMenu
import mods.eln.item.Lockout
import mods.eln.node.NodeMenus
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.sixnode.scada.DeviceRef
import mods.eln.sixnode.scada.MonitorView
import mods.eln.sixnode.scada.ScadaMonitorElement
import mods.eln.sixnode.scada.ScadaPart
import mods.eln.sixnode.scada.ScadaTransmitterElement
import mods.eln.sixnode.scada.readDeviceRefs
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.util.UUID

object ApsScadaCases {
    @JvmStatic fun cases(): List<TestCase> = listOf(Foundations(), Footprint())

    private class Footprint : TestCase {
        override fun id() = "aps02_multiblock_preview_uses_native_placement"
        override fun width() = 24
        override fun depth() = 24
        override fun height() = 12
        override fun floorDepth() = depth()

        override fun build(c: TestContext) {
            val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "preview-operator"))
            player.setGameMode(GameType.CREATIVE)
            val generator = Eln.findItemStack("Large Standby Gasoline Generator", 1)
            val item = generator.item as mods.eln.node.transparent.TransparentNodeItem
            player.setItemInHand(InteractionHand.MAIN_HAND, generator)
            val floor = c.at(9, 0, 9)
            player.snapTo(floor.x + .5, floor.y + 1.0, floor.z + 2.5, 180f, 0f)
            val hit = net.minecraft.world.phys.BlockHitResult(Vec3.atBottomCenterOf(floor.above()), Direction.UP, floor, false)
            val open = requireNotNull(item.footprint(player, hit))
            c.check("generator preview shows the exact free controller and ghost cells", open.refusal() == null &&
                open.cells().size == 4 && open.cells().all(c.level()::isEmptyBlock), open.toString())
            val obstruction = open.cells().last()
            c.level().setBlock(obstruction, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3)
            val blocked = item.footprint(player, hit)
            c.check("the same footprint reports an actual occupied ghost region", blocked != null && blocked.cells() == open.cells() &&
                blocked.refusal() != null && generator.count == 1, blocked.toString())
        }

        override fun measure(c: TestContext) {}
    }

    /** Donor monitor linking, offline and switch tests adapted to the native menu and slot. */
    private class Foundations : TestCase {
        override fun id() = "aps02_scada_monitor_link_radio_and_authorized_switch"
        override fun width() = 32
        override fun depth() = 16
        override fun height() = 28
        override fun floorDepth() = depth()

        override fun build(c: TestContext) {
            val at = c.at(2, 1, 3)
            val relayAt = c.at(7, 1, 3)
            val radioAt = c.at(27, 1, 3)
            val monitor = c.placeSix(5376, at) as ScadaMonitorElement
            val relay = c.placeSix(5120, relayAt) as OvercurrentRelayElement
            val transmitter = c.placeSix(5377, radioAt) as ScadaTransmitterElement
            val remote = c.placeSix(5120, radioAt.east()) as OvercurrentRelayElement
            relay.label = "Workshop Relay"
            remote.label = "Radio Relay"
            val player = TransportTestPlayer(c.level(), GameProfile(UUID.randomUUID(), "aps02-operator"))
            player.setGameMode(GameType.SURVIVAL)
            fun move(pos: net.minecraft.core.BlockPos) {
                player.snapTo(pos.x + .5, pos.y.toDouble(), pos.z + 1.5, 0f, 0f)
            }
            fun send(part: ScadaPart, id: Int, write: (DataOutputStream) -> Unit = {}) {
                val packet = ByteArrayOutputStream()
                DataOutputStream(packet).use { it.writeByte(id); write(it) }
                part.networkUnserialize(DataInputStream(ByteArrayInputStream(packet.toByteArray())), player)
            }
            try {
                player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("SCADA Linker", 1))
                move(relayAt)
                c.rightClick(player, relayAt, Direction.NORTH, Vec3(relayAt.x + .5, relayAt.y + .05, relayAt.z + .5))
                move(at)
                c.rightClick(player, at, Direction.NORTH, Vec3(at.x + .5, at.y + .05, at.z + .5))
                val manual = requireNotNull(DeviceRef.of(relay))
                val saved = CompoundTag().also(monitor::writeToNBT)
                c.check("native linker collected the named voxel slot and transferred it to the monitor",
                    readDeviceRefs(saved.getListOrEmpty("devices")) == listOf(manual), saved.toString())
                val menu = requireNotNull(NodeMenus.menu(19, player, monitor.sixNode, monitor.slot))
                player.containerMenu = menu
                monitor.refresh()
                fun view(): MonitorView = requireNotNull(monitor.snapshot(player, menu, true))
                send(monitor, ScadaMonitorElement.WATCH)
                c.check("alarm notifications are individually enabled in the active menu", view().watching, "")
                send(monitor, ScadaMonitorElement.WATCH)
                c.check("the menu can cancel its alarm subscription", !view().watching, "")
                val first = view()
                val row = first.lines.indexOfFirst { it.name.startsWith("Workshop Relay") }
                c.check("linked and transmitted devices share the monitor", row >= 0 &&
                    first.lines.any { it.name.startsWith("Radio Relay") && !it.linked }, first.lines.toString())
                val encoded = ByteArrayOutputStream()
                DataOutputStream(encoded).use(first::write)
                c.check("viewer snapshot round trips through the display packet", MonitorView.read(
                    DataInputStream(ByteArrayInputStream(encoded.toByteArray()))) == first, "")
                fun switch(view: MonitorView, closed: Boolean) = send(monitor, ScadaMonitorElement.CONTROL) {
                    it.writeInt(view.revision); it.writeByte(row); it.writeByte(0); it.writeBoolean(closed)
                }
                player.containerMenu = player.inventoryMenu
                switch(first, true)
                c.check("without the active monitor menu the switch command is refused", !relay.contact.closed, "")
                player.containerMenu = menu
                switch(first.copy(revision = first.revision - 1), true)
                c.check("a stale snapshot cannot operate another row", !relay.contact.closed, "")
                switch(first, true)
                c.check("authorized switching reaches the same native relay contact", relay.contact.closed, "")
                player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("Lockout Padlock", 1))
                Lockout.tryUse(relay, relay.coordonate, player)
                switch(view(), true)
                c.check("SCADA cannot override a worker lock", !relay.contact.closed, "")
                player.isShiftKeyDown = true
                Lockout.tryUse(relay, relay.coordonate, player)
                player.isShiftKeyDown = false
                switch(view(), true)
                repeat(2) { relay.logic.step(.05, 500.0, false) }
                switch(view(), false)
                switch(view(), true)
                c.check("the donor alarm row reflects a native protective trip", view().lines[row].alarm && !relay.contact.closed, "")

                remote.logic.pickup = 16.0
                move(radioAt.east())
                player.isShiftKeyDown = true
                player.setItemInHand(InteractionHand.MAIN_HAND, Eln.findItemStack("SCADA Linker", 1))
                c.rightClick(player, radioAt.east(), Direction.NORTH, Vec3(radioAt.x + 1.5, radioAt.y + .05, radioAt.z + .5))
                move(at)
                c.rightClick(player, at, Direction.NORTH, Vec3(at.x + .5, at.y + .05, at.z + .5))
                player.isShiftKeyDown = false
                c.check("authorized bulk settings copy the relay pickup and retain its trip", relay.logic.pickup == 16.0 &&
                    relay.telemetry().alarm && !relay.contact.closed, "")

                move(radioAt)
                player.containerMenu = requireNotNull(NodeMenus.menu(20, player, transmitter.sixNode, transmitter.slot))
                send(transmitter, ScadaPart.SET_CHANNEL) { it.writeUTF("Other channel") }
                move(at)
                player.containerMenu = menu
                monitor.refresh()
                c.check("when its channel vanishes the wireless row is offline and cannot switch",
                    view().lines.any { it.name.startsWith("Radio Relay") && it.controls.isEmpty() &&
                        it.info.any { reading -> reading.startsWith("Offline") } }, "")
                val copy = ScadaMonitorElement(monitor.sixNode, monitor.side, monitor.sixNodeElementDescriptor)
                copy.readFromNBT(saved)
                val loaded = CompoundTag().also(copy::writeToNBT)
                c.check("the native save round trip preserves devices and channel", loaded.getListOrEmpty("devices") ==
                    saved.getListOrEmpty("devices") && loaded.getStringOr("channel", "") == "SCADA", "")
            } finally {
                player.containerMenu = player.inventoryMenu
                player.inventory.clearContent()
            }
        }

        override fun measure(c: TestContext) {}
    }
}
