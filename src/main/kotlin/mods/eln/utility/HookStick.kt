package mods.eln.utility

import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.i18n.I18N.tr
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack

/** Donor hook-stick operation on native cutout contacts and rated fuse cartridges. */
class HookStickDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "hookstick") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Use on a cutout pole to open or close a fuse. Carry a rated pole fuse to replace a blown one."))
    }

    fun use(pole: DistributionPoleElement, player: Player, index: Int): Boolean {
        val fuse = pole.unit.fuses.getOrNull(index) ?: return false
        val level = player.level() as? ServerLevel ?: return false
        if (player.isSpectator || !player.mayBuild() || !level.mayInteract(player, pole.coordonate().pos())) return true
        fun say(message: String) = player.sendOverlayMessage(Component.literal(message))
        if (pole.lockout.isLocked) {
            say(pole.lockout.describe())
            return true
        }
        if (fuse.blown || !fuse.hasCartridge) {
            val spare = (0 until player.inventory.containerSize).asSequence().map(player.inventory::getItem)
                .firstOrNull { PoleHardware.fuse(it)?.let { item -> !item.spent && item.amps > 0 } == true }
            if (spare == null || !fuse.insertCartridge(spare)) {
                say(tr("You need a rated pole fuse."))
                return true
            }
            if (!player.isCreative) spare.shrink(1)
            player.inventory.setChanged()
            pole.unit.applyContacts()
        } else if (!pole.unit.operateFuse(index)) return true
        pole.needPublish()
        say(if (fuse.closed) tr("Cutout closed.") else tr("Cutout opened."))
        return true
    }

    companion object {
        const val ID = 902
    }
}
