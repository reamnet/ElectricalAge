package mods.eln.integration.cc

import dan200.computercraft.api.lua.IArguments
import dan200.computercraft.api.lua.ILuaContext
import dan200.computercraft.api.lua.LuaException
import dan200.computercraft.api.lua.MethodResult
import dan200.computercraft.api.peripheral.IComputerAccess
import dan200.computercraft.api.peripheral.IDynamicPeripheral
import dan200.computercraft.api.peripheral.IPeripheral
import dan200.computercraft.api.peripheral.PeripheralCapability
import mods.eln.misc.Direction
import mods.eln.node.NodeBlockEntity
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.voxel.AwgCablePart
import mods.eln.node.voxel.VoxelNode
import mods.eln.registry.ElnRegistry
import mods.eln.sixnode.electricalcable.UtilityCableElement
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.transparentnode.industrial.ScadaElement
import net.minecraft.server.level.ServerLevel
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent

/** Optional native port of the donor's dynamic peripheral. LGPL v3.0. */
object ComputerCraftIntegration {
    @JvmStatic fun register(event: RegisterCapabilitiesEvent) {
        event.registerBlockEntity(PeripheralCapability.get(), ElnRegistry.SIX_NODE_ENTITY.get()) { entity, _ ->
            peripheral(entity)
        }
        event.registerBlockEntity(PeripheralCapability.get(), ElnRegistry.VOXEL_NODE_ENTITY.get()) { entity, _ ->
            peripheral(entity)
        }
        event.registerBlockEntity(PeripheralCapability.get(), ElnRegistry.TRANSPARENT_NODE_ENTITY.get()) { entity, _ ->
            peripheral(entity)
        }
    }

    private fun peripheral(entity: NodeBlockEntity): IPeripheral? =
        if (entity.level is ServerLevel) NodePeripheral(entity) else null
}

internal class NodePeripheral(private val entity: NodeBlockEntity) : IDynamicPeripheral {
    override fun getType() = "eln"
    override fun getTarget() = entity
    override fun getMethodNames() = METHODS.copyOf()

    override fun callMethod(computer: IComputerAccess, context: ILuaContext, method: Int, arguments: IArguments): MethodResult {
        val name = METHODS.getOrNull(method) ?: throw LuaException("Unknown Electrical Age method")
        val args = List(arguments.count()) { arguments.get(it) }
        return context.executeMainThreadTask {
            try {
                arrayOf(run(name, args, computer.id))
            } catch (e: IllegalArgumentException) {
                throw LuaException(e.message)
            }
        }
    }

    private fun parts(): Map<String, Any> {
        val level = entity.level as? ServerLevel ?: return emptyMap()
        val pos = entity.blockPos
        if (entity.isRemoved || level.chunkSource.getChunkNow(pos.x shr 4, pos.z shr 4)?.getBlockEntity(pos) !== entity)
            return emptyMap()
        return when (val node = entity.node) {
            is SixNode -> buildMap {
                node.sideElementList.forEachIndexed { index, element ->
                    if (element == null || !ScadaDevices.supported(element)) return@forEachIndexed
                    val name = if (index < 6) Direction.fromInt(index).toEnumFacing().name.lowercase() else "slot_$index"
                    put(name, element)
                }
                if (node is VoxelNode) AwgCablePart.at(level, pos).filter { it.id >= 0 }.forEach { put("wire_${it.id}", it) }
            }
            is TransparentNode -> node.element?.takeIf { it is ScadaElement || ScadaDevices.supported(it) }
                ?.let { mapOf("block" to it) }.orEmpty()
            else -> emptyMap()
        }
    }

    private fun part(parts: Map<String, Any>, args: List<Any?>): Pair<Any, List<Any?>> {
        val key = args.firstOrNull() as? String
        if (key != null && key in parts) return parts.getValue(key) to args.drop(1)
        require(parts.size == 1) { "Select an equipment slot: ${parts.keys.joinToString(", ")}" }
        return parts.values.first() to args
    }

    private fun values(element: Any): Map<String, Any> {
        if (element is ScadaElement) return mapOf("powered" to element.unit.canCommand)
        if (element is UtilityCableElement) return buildMap {
            put("alarm", ScadaDevices.alarm(element))
            for ((index, core) in element.conductorLoads.withIndex()) {
                put("core_${index + 1}_voltage", core.u)
                put("core_${index + 1}_current", core.i)
            }
        }
        val result = linkedMapOf<String, Any>("alarm" to ScadaDevices.alarm(element))
        (element as? TelemetryDevice)?.telemetry()?.let { reading ->
            result["state"] = reading.state
            result.putAll(reading.readings.filterValues(Double::isFinite))
        }
        val contacts = ScadaDevices.contacts(element)
        if (contacts.isNotEmpty()) result["contacts"] = contacts.associate { it.label to it.closed }
        return result
    }

    internal fun run(method: String, args: List<Any?>, computer: Int): Any {
        val parts = parts()
        if (method == "getParts") return parts.mapValues { ScadaDevices.name(it.value) }
        val (element, rest) = part(parts, args)
        return when (method) {
            "getInfo" -> ScadaDevices.info(element)
            "getValues" -> values(element)
            "getActions" -> if (element is ScadaElement && element.automation.permitted(computer)) listOf("setClosed") else emptyList<String>()
            "call" -> {
                require(rest.size == 2 && rest[0] == "setClosed" && rest[1] is Boolean) { "Use call([slot,] 'setClosed', boolean)" }
                (element as? ScadaElement)?.automation?.command(computer, rest[1] as Boolean) == true
            }
            else -> throw IllegalArgumentException("Unknown Electrical Age method")
        }
    }

    override fun equals(other: IPeripheral?) = other is NodePeripheral && other.entity === entity

    companion object {
        private val METHODS = arrayOf("getParts", "getInfo", "getValues", "getActions", "call")
    }
}
