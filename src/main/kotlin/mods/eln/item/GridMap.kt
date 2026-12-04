package mods.eln.item

import mods.eln.Eln
import mods.eln.generic.GenericItemUsingDamageDescriptor
import mods.eln.gridnode.GridElement
import mods.eln.i18n.I18N.tr
import mods.eln.misc.Dimensions
import mods.eln.network.ElnNet
import mods.eln.node.NodeManager
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.transparent.TransparentNode
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.battery.BatteryInstrumentElement
import mods.eln.transparentnode.windturbine.WindTurbineElement
import mods.eln.transparentnode.standby.StandbyGeneratorElement
import mods.eln.transparentnode.renewable.SolarElement
import mods.eln.transparentnode.renewable.StringCombinerElement
import mods.eln.utility.DistributionPoleElement
import mods.eln.utility.distribution.IndustrialBoardElement
import mods.eln.utility.TransmissionElement
import mods.eln.utility.modular.ModularRecloserElement
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import kotlin.math.abs

/** The donor grid survey on the native grid element and paid span records. */
class GridMapDescriptor(name: String) : GenericItemUsingDamageDescriptor(name, "gridmap") {
    override fun addInformation(stack: ItemStack?, player: Player?, lines: MutableList<Any?>, advanced: Boolean) {
        lines.add(tr("Use to view nearby loaded grid equipment and overhead spans."))
    }

    override fun onItemRightClick(stack: ItemStack, world: Level, player: Player): ItemStack {
        if (player is ServerPlayer && world is ServerLevel && !player.cooldowns.isOnCooldown(stack)) {
            player.cooldowns.addCooldown(stack, 20)
            GridMap.send(player, world)
        }
        return stack
    }

    companion object { const val ID = 906 }
}

object GridMap {
    const val RANGE = 512
    private const val MAX_POINTS = 256
    private const val MAX_LINKS = 512

    enum class Kind { TOWER, POLE, SUBSTATION, RECLOSER, CUTOUT, OTHER, INDICATOR, STORAGE, GENERATION, DISTRIBUTION }
    data class Point(val x: Int, val z: Int, val kind: Kind, val alarm: Boolean, val name: String)
    data class Span(val a: Int, val b: Int)
    data class Survey(val px: Int, val pz: Int, val points: List<Point>, val links: List<Span>)

    private fun kind(e: GridElement): Kind = when (e) {
        is ModularRecloserElement -> Kind.RECLOSER
        is DistributionPoleElement -> when {
            e.kind.faultIndicator -> Kind.INDICATOR
            e.kind.recloser -> Kind.RECLOSER
            e.kind.cutout -> Kind.CUTOUT
            else -> Kind.POLE
        }
        is TransmissionElement -> Kind.TOWER
        is mods.eln.utility.SubstationElement, is mods.eln.utility.modular.ModularTransformerElement -> Kind.SUBSTATION
        is mods.eln.utility.modular.BusbarElement -> Kind.DISTRIBUTION
        is mods.eln.gridnode.electricalpole.ElectricalPoleElement -> Kind.POLE
        else -> Kind.OTHER
    }

    fun sample(player: ServerPlayer, level: ServerLevel): Survey {
        val origin = player.blockPosition()
        val dim = Dimensions.id(level)
        val nodes = NodeManager.instance.nodes.asSequence().filter { node ->
                val at = node.coordonate
                at.dimention == dim && abs(at.x - origin.x) <= RANGE && abs(at.z - origin.z) <= RANGE &&
                    level.chunkSource.getChunkNow(at.x shr 4, at.z shr 4) != null && level.mayInteract(player, at.pos())
        }
        val equipment = nodes.flatMap { node ->
            val devices: List<TelemetryDevice> = when (node) {
                is TransparentNode -> when (val element = node.element) {
                    is AdvancedBatteryElement, is WindTurbineElement, is StandbyGeneratorElement, is SolarElement,
                    is IndustrialBoardElement, is StringCombinerElement -> listOf(element as TelemetryDevice)
                    else -> emptyList()
                }
                is SixNode -> node.sideElementList.filterIsInstance<BatteryInstrumentElement>()
                else -> emptyList()
            }
            devices.asSequence().map { device -> node.coordonate.pos() to device }
        }.sortedWith(compareBy({ it.first.distSqr(origin) }, { it.first.asLong() })).take(48).map { (pos, device) ->
            val telemetry = device.telemetry()
            val kind = when (device) {
                is AdvancedBatteryElement, is BatteryInstrumentElement -> Kind.STORAGE
                is IndustrialBoardElement -> Kind.DISTRIBUTION
                else -> Kind.GENERATION
            }
            Point(pos.x, pos.z, kind, telemetry.alarm, telemetry.name)
        }.toList()
        val elements = nodes.mapNotNull { (it as? TransparentNode)?.element as? GridElement }
            .sortedWith(compareBy({ it.coordonate().pos().distSqr(origin) }, { it.coordonate().x }, { it.coordonate().y }, { it.coordonate().z }))
            .take(MAX_POINTS - equipment.size).toList()
        val indices = elements.withIndex().associate { it.value to it.index }
        val links = linkedSetOf<Span>()
        for ((i, element) in elements.withIndex()) for (link in element.gridLinkList) {
            if (links.size == MAX_LINKS) break
            val j = indices[link.getOtherElement(element)] ?: continue
            if (j > i) links.add(Span(i, j))
        }
        val points = elements.map { e ->
            val at = e.coordonate()
            val telemetry = (e as? TelemetryDevice)?.telemetry()
            Point(at.x, at.z, kind(e), telemetry?.alarm == true, telemetry?.name ?: e.label.ifEmpty { e.descriptor.name })
        }
        return Survey(origin.x, origin.z, points + equipment, links.toList())
    }

    fun send(player: ServerPlayer, level: ServerLevel) {
        val map = sample(player, level)
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeByte(Eln.packetGridSurvey.toInt())
            out.writeInt(map.px); out.writeInt(map.pz)
            out.writeShort(map.points.size)
            for (p in map.points) {
                out.writeInt(p.x); out.writeInt(p.z); out.writeByte(p.kind.ordinal); out.writeBoolean(p.alarm); out.writeUTF(p.name)
            }
            out.writeShort(map.links.size)
            for (link in map.links) { out.writeShort(link.a); out.writeShort(link.b) }
        }
        ElnNet.sendToPlayer(player, buffer)
    }

    @JvmStatic fun read(input: DataInputStream): Survey {
        val x = input.readInt()
        val z = input.readInt()
        val pointCount = input.readUnsignedShort()
        if (pointCount > MAX_POINTS) throw IOException("Invalid grid survey point count")
        val points = List(pointCount) {
            val px = input.readInt()
            val pz = input.readInt()
            val kind = Kind.entries.getOrNull(input.readUnsignedByte()) ?: throw IOException("Invalid grid survey device type")
            Point(px, pz, kind, input.readBoolean(), input.readUTF())
        }
        val linkCount = input.readUnsignedShort()
        if (linkCount > MAX_LINKS) throw IOException("Invalid grid survey link count")
        val links = List(linkCount) {
            val a = input.readUnsignedShort()
            val b = input.readUnsignedShort()
            if (a !in points.indices || b !in points.indices || a == b) throw IOException("Invalid grid survey endpoint")
            Span(a, b)
        }
        return Survey(x, z, points, links)
    }
}
