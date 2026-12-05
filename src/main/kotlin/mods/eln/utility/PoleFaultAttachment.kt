package mods.eln.utility

import mods.eln.Eln
import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.i18n.I18N
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Direction
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.Permissions
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.UUID

class PoleFaultAttachment private constructor(
    val circuit: Int,
    val facing: Direction,
    private val installer: UUID,
    private val paid: Boolean,
) {
    val detector = FaultIndicator(autoReset = false)

    fun accepts(player: ServerPlayer): Boolean =
        player.uuid == installer || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)

    fun item(): ItemStack = if (paid) Eln.findItemStack(NAME, 1) else ItemStack.EMPTY

    fun write() = CompoundTag().apply {
        putInt("circuit", circuit)
        putInt("facing", facing.int)
        store("installer", UUIDUtil.CODEC, installer)
        putBoolean("paid", paid)
        detector.write(this)
    }

    companion object {
        const val ID = 7897
        const val NAME = "Fault Indicator"
        const val ACKNOWLEDGE = 110
        const val RESET = 111
        const val REMOVE = 112

        fun install(circuit: Int, facing: Direction, player: ServerPlayer): PoleFaultAttachment =
            PoleFaultAttachment(circuit, facing, player.uuid, !player.hasInfiniteMaterials())

        fun read(tag: CompoundTag): PoleFaultAttachment? {
            val circuit = tag.getIntOr("circuit", -1)
            val facing = Direction.fromInt(tag.getIntOr("facing", -1))
            val owner = tag.read("installer", UUIDUtil.CODEC).orElse(null)
            if (circuit !in 40..42 || facing == null || facing.isY || owner == null) return null
            return PoleFaultAttachment(circuit, facing, owner, tag.getBooleanOr("paid", false)).also { it.detector.read(tag) }
        }

        fun circuitName(circuit: Int) = when (circuit) {
            40 -> tr("Service L1")
            41 -> tr("Service L2")
            else -> tr("Service 240 V")
        }

        fun register() {
            Eln.sharedItem.addElement(ID, FaultIndicatorItem())
        }
    }
}

private class FaultIndicatorItem : GenericItemUsingDamageDescriptor(
    I18N.TR_NAME(I18N.Type.NONE, PoleFaultAttachment.NAME), "fault_indicator_pole"
) {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Select a single service circuit on a distribution pole, then use this item on it."))
        lines.add(tr("The pole menu acknowledges or resets a latched fault and removes the indicator."))
    }
}
