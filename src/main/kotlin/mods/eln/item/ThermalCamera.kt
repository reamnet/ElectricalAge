package mods.eln.item

import mods.eln.Eln
import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Dimensions
import mods.eln.network.ElnNet
import mods.eln.node.NodeBase
import mods.eln.node.NodeManager
import mods.eln.node.six.SixNode
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.voxel.VoxelNode
import mods.eln.sim.Ambient
import mods.eln.sim.PhysicalConstant
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException

class ThermalCameraDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "thermalcamera") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Hold in your main hand to see nearby machinery and cable temperatures."))
        lines.add(tr("Range: %1$ blocks", ThermalCamera.RANGE))
    }

    override fun onUpdate(stack: ItemStack, world: Level, entity: Entity, slot: Int, held: Boolean) {
        if (entity is ServerPlayer && world is ServerLevel && entity.mainHandItem === stack &&
            !entity.isSpectator && world.gameTime % 20L == 0L) ThermalCamera.send(entity, world)
    }

    companion object { const val ID = 899 }
}

/** Hottest load selection and ironbow scale adapted from the donor ThermalCamera.kt. */
object ThermalCamera {
    const val RANGE = 24
    private const val MAX_SPOTS = 64
    private val colours = arrayOf(
        floatArrayOf(.05f, .05f, .35f), floatArrayOf(.45f, .05f, .6f), floatArrayOf(.85f, .15f, .2f),
        floatArrayOf(1f, .6f, .05f), floatArrayOf(1f, .95f, .5f), floatArrayOf(1f, 1f, 1f)
    )

    data class Spot(val pos: BlockPos, val celsius: Float)
    data class Image(val dimension: Int, val ambient: Float, val spots: List<Spot>)

    fun hottest(node: NodeBase): Double? {
        val temperatures = when (node) {
            is SixNode -> node.sideElementList.asSequence().filterNotNull().flatMap { part -> part.thermalLoadList.asSequence().map { it.Tc } }
            is TransparentNode -> node.element?.thermalLoadList.orEmpty().asSequence().map { it.Tc }
            else -> emptySequence()
        }
        val cables = (node as? VoxelNode)?.cableStates()?.asSequence()?.map { it[2] } ?: emptySequence()
        return (temperatures + cables).filter { it.isFinite() }.maxOrNull()?.plus(PhysicalConstant.Tamb)
    }

    fun sample(player: ServerPlayer, world: ServerLevel): Image {
        val dimension = Dimensions.id(world)
        val eye = player.eyePosition
        val spots = NodeManager.instance.nodes.asSequence().mapNotNull { node ->
            val coord = node.coordonate
            val pos = coord.pos()
            val distance = Vec3.atCenterOf(pos).distanceToSqr(eye)
            if (coord.dimention == dimension && distance <= RANGE * RANGE &&
                world.chunkSource.getChunkNow(coord.x shr 4, coord.z shr 4) != null) {
                hottest(node)?.takeIf { it.toFloat().isFinite() }?.let { distance to Spot(pos, it.toFloat()) }
            } else null
        }.sortedBy { it.first }.take(MAX_SPOTS * 2).map { it.second }.filter { spot ->
            val trace = world.clip(ClipContext(eye, Vec3.atCenterOf(spot.pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
            trace.type == HitResult.Type.MISS || trace.blockPos == spot.pos
        }.take(MAX_SPOTS).toList()
        return Image(dimension, (Ambient.relative(world, player.blockPosition()) + PhysicalConstant.Tamb).toFloat(), spots)
    }

    fun send(player: ServerPlayer, world: ServerLevel) {
        val image = sample(player, world)
        val packet = ByteArrayOutputStream(9 + image.spots.size * 12)
        DataOutputStream(packet).use { out ->
            out.writeByte(Eln.packetThermalImage.toInt())
            out.writeInt(image.dimension)
            out.writeFloat(image.ambient)
            out.writeShort(image.spots.size)
            for (spot in image.spots) {
                out.writeLong(spot.pos.asLong())
                out.writeFloat(spot.celsius)
            }
        }
        ElnNet.sendToPlayer(player, packet)
    }

    @JvmStatic fun read(input: DataInputStream): Image {
        val dimension = input.readInt()
        val ambient = input.readFloat()
        val count = input.readUnsignedShort()
        if (!ambient.isFinite() || count > MAX_SPOTS) throw IOException("Invalid thermal camera frame")
        val spots = List(count) { Spot(BlockPos.of(input.readLong()), input.readFloat()) }.filter { it.celsius.isFinite() }
        return Image(dimension, ambient, spots)
    }

    @JvmStatic fun color(level: Float): Int {
        val x = level.coerceIn(0f, 1f) * (colours.size - 1)
        val i = x.toInt().coerceAtMost(colours.size - 2)
        val portion = x - i
        fun channel(c: Int) = ((colours[i][c] + (colours[i + 1][c] - colours[i][c]) * portion) * 255).toInt()
        return (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
    }
}
