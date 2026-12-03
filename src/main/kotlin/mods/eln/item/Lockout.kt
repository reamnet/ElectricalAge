package mods.eln.item

import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Coordonate
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.UUID

/** Ported from the donor Lockout.kt under LGPL v3. */
class LockoutPadlockDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "lockoutpadlock") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Use on a supported switch to lock it open. Use again to remove your lock."))
    }

    companion object {
        const val ID = 900
    }
}

interface Lockable {
    val lockout: Lockout
    fun lockoutChanged()
}

/** Each worker may remove their own lock. Other locks remain until their owners release them. */
class Lockout {
    private val locks = LinkedHashMap<UUID, String>()
    val isLocked get() = locks.isNotEmpty()

    fun describe(): String = tr("Locked out by %1$", locks.values.joinToString(", "))

    fun writeToNBT(nbt: CompoundTag) {
        if (!isLocked) return
        val list = ListTag()
        for ((id, name) in locks) {
            list.add(CompoundTag().apply {
                putString("id", id.toString())
                putString("name", name)
            })
        }
        nbt.put("lockout", list)
    }

    fun readFromNBT(nbt: CompoundTag) {
        locks.clear()
        for (entry in nbt.getListOrEmpty("lockout")) {
            if (entry !is CompoundTag || locks.size >= MAX_LOCKS) continue
            val id = runCatching { UUID.fromString(entry.getStringOr("id", "")) }.getOrNull() ?: continue
            locks[id] = entry.getStringOr("name", "").take(32)
        }
    }

    companion object {
        private const val MAX_LOCKS = 32

        @JvmStatic fun tryUse(device: Lockable, location: Coordonate, player: Player): Boolean {
            if (GenericItemUsingDamageDescriptor.getDescriptor(player.mainHandItem) !is LockoutPadlockDescriptor) return false
            val level = player.level() as? ServerLevel ?: return false
            if (player.isSpectator || !player.mayBuild() || !level.mayInteract(player, location.pos())) return true
            val lockout = device.lockout
            val locks = lockout.locks
            val message = when {
                locks.remove(player.uuid) != null -> if (lockout.isLocked) lockout.describe() else tr("You removed the last lock.")
                locks.size >= MAX_LOCKS -> tr("This device has no room for another lock.")
                else -> {
                    locks[player.uuid] = player.name.string.take(32)
                    lockout.describe()
                }
            }
            device.lockoutChanged()
            player.sendOverlayMessage(Component.literal(message))
            return true
        }
    }
}
