package mods.eln.sixnode.scada

import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.generic.ItemNbt
import mods.eln.i18n.I18N.tr
import mods.eln.item.EquipmentPick
import mods.eln.nuclear.NuclearScadaTelemetry
import mods.eln.nuclear.NuclearFluidModule
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult

/** Donor collect-then-transfer linker. Entries that a monitor cannot accept stay on the tool. */
class ScadaLinkerDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "scadalinker") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Use on equipment to collect it, then use on a SCADA Monitor."))
        lines.add(tr("%1$ devices collected.", stack?.let(::refs)?.size ?: 0))
        if (stack != null && ItemNbt.get(stack)?.contains(BULK) == true) lines.add(tr("Configuration copied. Sneak-use a monitor to apply it."))
    }

    override fun onItemRightClick(stack: ItemStack, level: Level, player: Player): ItemStack {
        if (player is ServerPlayer && player.isShiftKeyDown &&
            player.pick(player.blockInteractionRange(), 1f, false).type == HitResult.Type.MISS) {
            ItemNbt.edit(stack) { it.remove(LIST); it.remove(BULK) }
            player.inventory.setChanged()
            player.sendOverlayMessage(Component.literal(tr("SCADA Linker cleared.")))
        }
        return stack
    }

    override fun onItemUse(stack: ItemStack, player: Player?, world: Level, x: Int, y: Int, z: Int,
                           side: Int, vx: Float, vy: Float, vz: Float): Boolean {
        if (player == null) return false
        if (world !is ServerLevel || player !is ServerPlayer) return false
        val pos = BlockPos(x, y, z)
        if (player.isSpectator || !player.mayBuild() || !world.mayInteract(player, pos)) return true
        val element = EquipmentPick.at(world, player, pos, side, vx, vy, vz)
        if (mods.eln.nuclear.NuclearEquipmentLinks.pair(player, pos, element)) return true
        if (element is ScadaMonitorElement) {
            if (player.isShiftKeyDown) {
                val config = ItemNbt.get(stack)?.getCompound(BULK)?.orElse(null)
                val count = if (config == null) 0 else element.applyBulk(config, player)
                player.sendOverlayMessage(Component.literal(if (config == null) tr("Sneak-use equipment to copy its configuration first.")
                    else tr("Applied configuration to %1$ linked devices.", count)))
                return true
            }
            val refs = refs(stack)
            val accepted = element.addDevices(refs, player)
            save(stack, refs - accepted.toSet())
            player.inventory.setChanged()
            player.sendOverlayMessage(Component.literal(tr("%1$ devices added to the monitor.", accepted.size)))
            return true
        }
        val ref = when {
            element is EquipmentPick.LocatedAwg -> DeviceRef.cable(element.node, element.cable)
            element != null && ScadaDevices.supported(element) -> DeviceRef.of(element)
            else -> NuclearFluidModule.capture(player, pos)?.let { DeviceRef.fluidModule(it, world) }
                ?: NuclearScadaTelemetry.capture(player, pos)?.let { DeviceRef.reactor(it, world) }
        }
        if (ref == null || !world.mayInteract(player, ref.pos)) return false
        if (player.isShiftKeyDown && element != null) {
            val settings = ScadaBulkSettings.capture(element)
            if (settings != null) {
                ItemNbt.edit(stack) { tag -> tag.put(BULK, CompoundTag().apply {
                    putInt("id", ref.deviceId)
                    putBoolean("mounted", ref.slot >= 0)
                    put("settings", settings)
                }) }
                player.inventory.setChanged()
                player.sendOverlayMessage(Component.literal(tr("Configuration copied.")))
                return true
            }
        }
        val name = when (element) {
            null -> if (ref.fluidModule) tr("Reactor Fluid Control Module") else tr("Nuclear Reactor")
            is EquipmentPick.LocatedAwg -> ScadaDevices.name(element.cable)
            else -> ScadaDevices.name(element)
        }
        collect(stack, player, ref, name)
        return true
    }

    private fun collect(stack: ItemStack, player: ServerPlayer, ref: DeviceRef, name: String) {
        val refs = refs(stack)
        if (ref !in refs && refs.size == ScadaMonitorElement.MAX_DEVICES) {
            player.sendOverlayMessage(Component.literal(tr("The SCADA Linker is full.")))
            return
        }
        val updated = (refs + ref).distinct()
        save(stack, updated)
        player.inventory.setChanged()
        player.sendOverlayMessage(Component.literal(tr("Collected %1$ (%2$ in the linker).", name, updated.size)))
    }

    companion object {
        const val ID = 905
        private const val LIST = "scadaDevices"
        private const val BULK = "scadaConfiguration"
        private fun refs(stack: ItemStack) = ItemNbt.get(stack)?.getListOrEmpty(LIST)?.let(::readDeviceRefs).orEmpty()
        private fun save(stack: ItemStack, destinations: List<DeviceRef>) {
            ItemNbt.edit(stack) { t -> t.put(LIST, ListTag().apply { destinations.forEach { add(it.write()) } }) }
        }
    }
}

internal fun readDeviceRefs(list: ListTag): List<DeviceRef> =
    list.asSequence().take(ScadaMonitorElement.MAX_DEVICES).mapNotNull { tag ->
        (tag as? net.minecraft.nbt.CompoundTag)?.let(DeviceRef::read)
    }.distinct().toList()
