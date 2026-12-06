package mods.eln.sixnode.scada

import mods.eln.api.Meters
import mods.eln.i18n.I18N.tr
import mods.eln.mechanical.GeneratorElement
import mods.eln.misc.Dimensions
import mods.eln.misc.Utils
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeElement
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.node.voxel.AwgCablePart
import mods.eln.node.voxel.VoxelNode
import mods.eln.nuclear.NuclearReactorBinding
import mods.eln.oil.CompactTurbineElement
import mods.eln.sixnode.electricalbreaker.ElectricalBreakerElement
import mods.eln.sixnode.electricalcable.UtilityCableElement
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.transparentnode.FuelGeneratorElement
import mods.eln.transparentnode.battery.BatteryElement
import mods.eln.transparentnode.battery.AdvancedBatteryElement
import mods.eln.transparentnode.industrial.ScadaLink
import mods.eln.transparentnode.standby.AtsElement
import mods.eln.transparentnode.standby.StandbyGeneratorElement
import mods.eln.transparentnode.renewable.SolarElement
import mods.eln.transparentnode.renewable.StringCombinerElement
import mods.eln.transparentnode.turbine.TurbineElement
import mods.eln.transparentnode.ups.UpsElement
import mods.eln.transparentnode.waterturbine.WaterTurbineElement
import mods.eln.transparentnode.windturbine.WindTurbineElement
import mods.eln.utility.BreakerPanelElement
import mods.eln.utility.distribution.IndustrialBoardElement
import mods.eln.utility.DistributionKind
import mods.eln.utility.DistributionPoleElement
import mods.eln.utility.SubstationElement
import mods.eln.utility.modular.BusbarElement
import mods.eln.utility.modular.ModularDisconnectElement
import mods.eln.utility.modular.ModularRecloserElement
import mods.eln.utility.modular.ModularTransformerElement
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtOps
import net.minecraft.server.level.ServerLevel
import kotlin.math.abs

/** Donor DeviceRef, using 26.3's element slot and the native reactor binding for protected instruments. */
data class DeviceRef(val x: Int, val y: Int, val z: Int, val dimension: Int, val slot: Int,
                     val deviceId: Int, val reactor: NuclearReactorBinding? = null, val cablePart: Int = -1) {
    val fluidModule get() = slot == FLUID_MODULE
    val pos get() = BlockPos(x, y, z)

    fun write() = CompoundTag().apply {
        putInt("x", x); putInt("y", y); putInt("z", z); putInt("dim", dimension)
        putInt("slot", slot); putInt("device", deviceId)
        reactor?.let { store("reactor", NuclearReactorBinding.CODEC, it) }
        if (cablePart >= 0) putInt("cablePart", cablePart)
    }

    fun loaded(world: ServerLevel): Boolean =
        Dimensions.id(world) == dimension && world.isInWorldBounds(pos) &&
            world.chunkSource.getChunkNow(x shr 4, z shr 4) != null

    fun element(world: ServerLevel): Any? {
        if (reactor != null || Dimensions.id(world) != dimension) return null
        val node = ScadaLink.loadedNode(world, pos)
        if (slot == AWG) return ((node as? VoxelNode)?.partById(cablePart) as? AwgCablePart)?.takeIf { it.wireId() == deviceId }
        val candidate = when (node) {
            is SixNode -> if (slot in node.sideElementList.indices) node.getElement(slot) else null
            is TransparentNode -> if (slot == TRANSPARENT) node.element else null
            else -> null
        }
        return candidate?.takeIf { of(it) == this }
    }

    companion object {
        private const val TRANSPARENT = -1
        private const val REACTOR = -2
        private const val AWG = -3
        private const val FLUID_MODULE = -4

        fun read(t: CompoundTag): DeviceRef? {
            val slot = t.getIntOr("slot", Int.MIN_VALUE)
            val reactor = t.get("reactor")?.let { NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, it).result().orElse(null) }
            val id = t.getIntOr("device", -1)
            val cablePart = t.getIntOr("cablePart", -1)
            if (slot < FLUID_MODULE || (slot == AWG) != (cablePart >= 0) ||
                (slot == REACTOR || slot == FLUID_MODULE) != (reactor != null) || (reactor == null && id < 0)) return null
            val ref = DeviceRef(t.getIntOr("x", 0), t.getIntOr("y", 0), t.getIntOr("z", 0),
                t.getIntOr("dim", Int.MIN_VALUE), slot, id, reactor, cablePart)
            return ref.takeIf { reactor == null || reactor.position() == ref.pos }
        }

        fun of(element: Any): DeviceRef? = when (element) {
            is SixNodeElement -> element.sixNode?.coordonate?.let {
                DeviceRef(it.x, it.y, it.z, it.dimention, element.slot, element.sixNodeElementDescriptor.parentItemDamage)
            }
            is TransparentNodeElement -> element.node?.coordonate?.let {
                DeviceRef(it.x, it.y, it.z, it.dimention, TRANSPARENT, element.descriptor.parentItemDamage)
            }
            else -> null
        }

        fun reactor(binding: NuclearReactorBinding, level: ServerLevel): DeviceRef = binding.position().let {
            DeviceRef(it.x, it.y, it.z, Dimensions.id(level), REACTOR, -1, binding)
        }

        fun fluidModule(binding: NuclearReactorBinding, level: ServerLevel): DeviceRef = binding.position().let {
            DeviceRef(it.x, it.y, it.z, Dimensions.id(level), FLUID_MODULE, -1, binding)
        }

        fun cable(node: VoxelNode, cable: AwgCablePart): DeviceRef? = node.coordonate?.let {
            cable.id.takeIf { it >= 0 }?.let { id -> DeviceRef(it.x, it.y, it.z, it.dimention, AWG, cable.wireId(), cablePart = id) }
        }
    }
}

data class ScadaContact(val circuit: Int, val label: String, val closed: Boolean)

/** Donor monitor names, measurement rows and alarm classification, backed by native devices. */
object ScadaDevices {
    fun supported(element: Any): Boolean = when (element) {
        is DistributionPoleElement -> element.faultAttachment != null || element.kind.faultIndicator || element.kind.recloser ||
            element.kind.cutout || element.kind == DistributionKind.AIR_BREAK_THREE
        is TelemetryDevice, is ElectricalBreakerElement, is BreakerPanelElement, is SubstationElement,
        is ModularDisconnectElement, is ModularTransformerElement, is ModularRecloserElement, is BusbarElement,
        is UtilityCableElement, is FuelGeneratorElement, is StandbyGeneratorElement, is GeneratorElement,
        is TurbineElement, is CompactTurbineElement, is WaterTurbineElement, is WindTurbineElement,
        is BatteryElement, is UpsElement -> true
        else -> false
    }

    fun name(element: Any): String {
        val (kind, label) = when (element) {
            is SixNodeElement -> element.sixNodeElementDescriptor.name to element.label
            is TransparentNodeElement -> element.descriptor.name to element.label
            is AwgCablePart -> element.telemetry().name to ""
            else -> return tr("Device")
        }
        return if (label.isEmpty()) kind else "$label ($kind)"
    }

    fun info(element: Any): List<String> = when (element) {
        is BatteryElement -> listOf(
            tr("Life: %1$  Charge: %2$", Utils.plotPercent(element.batteryProcess.life),
                Utils.plotPercent(element.batteryProcess.energy / maxOf(1e-9, element.batteryProcess.energyMax))),
            tr("Temperature: %1$", Utils.plotCelsius(element.thermalLoad.Tc)))
        is ElectricalBreakerElement -> listOf(tr("Input: %1$  Current: %2$", Meters.volts(element.aLoad.u),
            Meters.amps(element.switchResistor.current)), tr("Pickup: %1$", Meters.amps(element.tripAmpsNow())))
        is BreakerPanelElement -> probe(element.waila) + element.branches.mapIndexedNotNull { index, branch ->
            if (branch.rating <= 0) null else tr("Circuit %1$: %2$ / %3$", index + 1, Meters.volts(branch.load.u),
                Meters.amps(branch.contact.current))
        }
        is SubstationElement -> listOf(tr("Input: %1$  Output: %2$",
            Meters.volts(element.inputs.maxOf { abs(it.u) }), Meters.volts(element.outputs.maxOf { abs(it.u) })),
            if (element.protection.tripped) tr("Protection tripped") else tr("Protection ready"))
        is TelemetryDevice -> element.telemetry().let { sample ->
            listOf(sample.state.replace('_', ' ')) + sample.readings.map { (key, value) ->
                when {
                    key.endsWith("_v") -> "${key.dropLast(2).replace('_', ' ')}: ${Meters.volts(value)}"
                    key.endsWith("_a") -> "${key.dropLast(2).replace('_', ' ')}: ${Meters.amps(value)}"
                    key.endsWith("_w") -> "${key.dropLast(2).replace('_', ' ')}: ${Utils.plotPower("", value).trim()}"
                    key.endsWith("_c") -> "${key.dropLast(2).replace('_', ' ')}: ${Meters.celsius(value)}"
                    key.endsWith("_j") -> "${key.dropLast(2).replace('_', ' ')}: ${Utils.plotEnergy(value).trim()}"
                    key == "state_of_charge" -> tr("State of charge: %1$", Utils.plotPercent(value).trim())
                    key == "remaining_seconds" -> if (value > 0) tr("Runtime: %1$", Utils.plotTime("", value).trim()) else tr("Runtime: —")
                    else -> "${key.replace('_', ' ')}: ${Meters.number(value)}"
                }
            }
        }
        is SixNodeElement -> probe(element.waila.orEmpty())
        is TransparentNodeElement -> probe(element.waila)
        else -> emptyList()
    }

    private fun probe(readings: Map<String, String>): List<String> = readings
        .filterKeys { !it.contains("Subsystem") }.map { (key, value) -> "$key: " + value.replace(Regex("§."), "").trim() }

    fun alarm(element: Any): Boolean = when (element) {
        is TelemetryDevice -> element.telemetry().alarm
        is ElectricalBreakerElement -> element.remoteTripLatched
        is BreakerPanelElement -> element.branches.any { it.breaker.tripped }
        is SubstationElement -> element.protection.tripped
        is ModularRecloserElement -> element.control.locked
        is UtilityCableElement -> element.insulationFailed || element.isBurnt
        is SixNodeElement -> element.isBurnt
        is TransparentNodeElement -> element.isBurnt
        else -> false
    }

    fun contacts(element: Any): List<ScadaContact> = when (element) {
        is WindTurbineElement -> if (element.pmg != null) listOf(ScadaContact(0, tr("Turbine"), element.isEnabled)) else emptyList()
        is StandbyGeneratorElement -> if (element.unit.tier.diesel != null)
            listOf(ScadaContact(0, tr("Generator"), element.unit.running || element.unit.mode == mods.eln.transparentnode.standby.StandbyMode.MANUAL))
            else emptyList()
        is AdvancedBatteryElement -> listOf(ScadaContact(0, tr("Battery"), element.enabled))
        is OvercurrentRelayElement -> listOf(ScadaContact(0, tr("Relay"), element.contact.closed))
        is ElectricalBreakerElement -> listOf(ScadaContact(0, tr("Breaker"), element.switchState))
        is BreakerPanelElement -> element.branches.mapIndexedNotNull { i, b ->
            if (b.rating <= 0) null else ScadaContact(i, tr("Circuit %1$", i + 1), b.breaker.enabled && !b.breaker.tripped)
        }
        is IndustrialBoardElement -> element.circuits.map { ScadaContact(it, element.circuitName(it), element.closed(it)) }
        is AtsElement -> listOf(ScadaContact(0, tr("Enable"), element.unit.enabled))
        is SolarElement -> listOf(ScadaContact(0, tr("Inverter"), element.unit.enabled))
        is StringCombinerElement -> listOf(ScadaContact(0, tr("PV string breakers"), element.closed.any { it }))
        is DistributionPoleElement -> when {
            element.kind.recloser -> listOf(ScadaContact(0, tr("Recloser"), element.unit.recloser.closed))
            element.kind.cutout -> element.unit.fuses.mapIndexedNotNull { i, fuse ->
                if (!fuse.blown && fuse.hasCartridge) ScadaContact(i, tr("Cutout %1$", i + 1), fuse.closed) else null
            }
            element.kind == DistributionKind.AIR_BREAK_THREE -> listOf(ScadaContact(0, tr("Switch"), element.unit.gangClosed))
            else -> emptyList()
        }
        is ModularTransformerElement -> listOf(ScadaContact(0, tr("Windings"), element.energized))
        is ModularDisconnectElement -> listOf(ScadaContact(0, tr("Switch"), element.closed))
        is ModularRecloserElement -> listOf(ScadaContact(0, tr("Recloser"), element.control.closed))
        else -> emptyList()
    }
}
