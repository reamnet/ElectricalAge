package mods.eln.item

import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.generic.ItemNbt
import mods.eln.ghost.GhostBlock
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Coordonate
import mods.eln.network.ClientValues
import mods.eln.node.NodeBlock
import mods.eln.node.NodeManager
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeBlock
import mods.eln.node.six.SixNodeElement
import mods.eln.node.six.SixNodeEntity
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.node.voxel.VoxelNode
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3
import java.io.DataInputStream
import java.util.function.Consumer

/** Donor Label Gun with the destination's node pick and custom item data. */
class LabelGunDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "labelgun") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Use in the air to type a label. Labeling equipment costs one paper. Empty text removes its label."))
        if (stack != null && text(stack).isNotEmpty()) lines.add(tr("Label: %1$", text(stack)))
    }

    override fun onItemRightClick(stack: ItemStack, level: Level, player: Player): ItemStack {
        if (level.isClientSide && player.mainHandItem === stack) openEditor.accept(text(stack))
        return stack
    }

    override fun onItemUse(stack: ItemStack, player: Player?, world: Level, x: Int, y: Int, z: Int,
                           side: Int, vx: Float, vy: Float, vz: Float): Boolean {
        if (player == null) return false
        val pos = BlockPos(x, y, z)
        val block = world.getBlockState(pos).block
        if (block !is NodeBlock && block !is GhostBlock) return false
        if (world !is ServerLevel) return true
        if (!player.mayBuild() || player.isSpectator || !world.mayInteract(player, pos)) return true
        val element = if (block is GhostBlock) GhostBlock.owner(world, pos) else {
            when (val node = NodeManager.instance.getNodeFromCoordonate(Coordonate(pos, world))) {
                is VoxelNode -> node.aimed(VoxelNode.eyeOf(player), Vec3(x.toDouble() + vx, y.toDouble() + vy, z.toDouble() + vz))
                    .element().takeIf { it >= 0 }?.let(node::getElement)
                is SixNode -> (world.getBlockEntity(pos) as? SixNodeEntity)?.let { entity ->
                    val point = Vec3(x.toDouble() + vx, y.toDouble() + vy, z.toDouble() + vz)
                    val hit = BlockHitResult(point, net.minecraft.core.Direction.from3DDataValue(side), pos, false)
                    SixNodeBlock.sideAt(entity, pos, hit)?.let(node::getElement)
                }
                is TransparentNode -> node.element
                else -> null
            }
        }
        val owner = when (element) {
            is TransparentNodeElement -> element.coordonate().pos()
            is SixNodeElement -> element.coordonate.pos()
            else -> return true
        }
        if (world.mayInteract(player, owner)) apply(element, player, stack)
        return true
    }

    fun apply(element: Any, player: Player, stack: ItemStack) {
        val current = when (element) {
            is SixNodeElement -> element.label
            is TransparentNodeElement -> element.label
            else -> return
        }
        val label = text(stack)
        if (label == current) return
        if (label.isNotEmpty() && !player.isCreative) {
            val paper = (0 until player.inventory.containerSize).asSequence().map(player.inventory::getItem)
                .firstOrNull { it.`is`(Items.PAPER) }
            if (paper == null) {
                player.sendOverlayMessage(Component.literal(tr("The label gun needs paper.")))
                return
            }
            paper.shrink(1)
            player.inventory.setChanged()
        }
        when (element) {
            is SixNodeElement -> { element.label = label; element.needPublish() }
            is TransparentNodeElement -> { element.label = label; element.needPublish() }
        }
        player.sendOverlayMessage(Component.literal(if (label.isEmpty()) tr("Label removed.") else tr("Labelled \"%1$\".", label)))
    }

    companion object {
        const val ID = 908
        const val MAX_LABEL = 32
        @JvmField var openEditor: Consumer<String> = Consumer {}
        private fun text(stack: ItemStack) = clean(ItemNbt.get(stack)?.getStringOr("label", "") ?: "")
        @JvmStatic fun clean(text: String) = ClientValues.cut(text.filterNot { it.isISOControl() || it == '§' }.trim(), MAX_LABEL)

        @JvmStatic fun receive(input: DataInputStream, player: ServerPlayer) {
            val stack = player.mainHandItem
            if (GenericItemUsingDamageDescriptor.getDescriptor(stack) !is LabelGunDescriptor || player.isSpectator) return
            val label = clean(input.readUTF())
            ItemNbt.edit(stack) { it.putString("label", label) }
            player.inventory.setChanged()
        }
    }
}
