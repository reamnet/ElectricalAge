package mods.eln.item

import mods.eln.ghost.GhostBlock
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.player.Player
import mods.eln.misc.Coordonate
import mods.eln.node.NodeManager
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeBlock
import mods.eln.node.six.SixNodeEntity
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.voxel.VoxelNode
import mods.eln.node.voxel.AwgCablePart
import mods.eln.node.voxel.ValvePart
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

/** Native mounted-device hit resolution shared by the Label Gun and SCADA Linker. */
object EquipmentPick {
    data class LocatedValve(val node: VoxelNode, val valve: ValvePart)
    data class LocatedAwg(val node: VoxelNode, val cable: AwgCablePart)

    fun at(world: ServerLevel, player: Player, pos: BlockPos, side: Int, vx: Float, vy: Float, vz: Float): Any? {
        if (world.getBlockState(pos).block is GhostBlock) return GhostBlock.owner(world, pos)
        val point = Vec3(pos.x.toDouble() + vx, pos.y.toDouble() + vy, pos.z.toDouble() + vz)
        return when (val node = NodeManager.instance.getNodeFromCoordonate(Coordonate(pos, world))) {
            is VoxelNode -> {
                val aim = node.aimed(VoxelNode.eyeOf(player), point)
                aim.element().takeIf { it >= 0 }?.let(node::getElement)
                    ?: node.awgAt(aim.part())?.let { LocatedAwg(node, it) }
                    ?: (node.parts.getOrNull(aim.part()) as? ValvePart)?.let { LocatedValve(node, it) }
            }
            is SixNode -> (world.getBlockEntity(pos) as? SixNodeEntity)?.let { entity ->
                val hit = BlockHitResult(point, net.minecraft.core.Direction.from3DDataValue(side), pos, false)
                SixNodeBlock.sideAt(entity, pos, hit)?.let(node::getElement)
            }
            is TransparentNode -> node.element
            else -> null
        }
    }
}
