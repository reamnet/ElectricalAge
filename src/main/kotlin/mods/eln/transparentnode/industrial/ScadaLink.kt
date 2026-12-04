package mods.eln.transparentnode.industrial

import mods.eln.i18n.I18N.tr
import mods.eln.misc.Coordonate
import mods.eln.node.DeviceTelemetry
import mods.eln.node.NodeManager
import mods.eln.node.RemoteSwitch
import mods.eln.node.TelemetryDevice
import mods.eln.node.six.SixNode
import mods.eln.node.six.SixNodeElement
import mods.eln.node.transparent.TransparentNode
import mods.eln.node.transparent.TransparentNodeElement
import mods.eln.transparentnode.switchgear.SwitchgearElement
import mods.eln.utility.*
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel

/** Resolve each operation afresh. No stale node cache, chunk requests or cross-world lookup. */
object ScadaLink {
    private fun targetNode(owner: ScadaElement, address: Long): mods.eln.node.NodeBase? {
        if(address==Long.MIN_VALUE)return null
        val c=owner.node?.coordonate ?: return null
        val at=BlockPos.of(address)
        if(at.distSqr(c.pos())>256.0*256)return null
        val world=c.world() as? ServerLevel ?: return null
        return loadedNode(world, at)
    }
    fun loadedNode(world: ServerLevel, at: BlockPos): mods.eln.node.NodeBase? {
        if (!world.isInWorldBounds(at) || world.chunkSource.getChunkNow(at.x shr 4, at.z shr 4) == null) return null
        return NodeManager.instance?.getNodeFromCoordonate(Coordonate(at, world))
    }
    fun target(owner: ScadaElement, address: Long): TransparentNodeElement? = (targetNode(owner, address) as? TransparentNode)?.element

    internal fun device(owner: ScadaElement, address: Long, circuit: Int): Any? = when (val node = targetNode(owner, address)) {
        is TransparentNode -> node.element
        is SixNode -> if (circuit in node.sideElementList.indices) node.getElement(circuit) else null
        else -> null
    }

    fun telemetry(owner: ScadaElement, address: Long, circuit: Int): DeviceTelemetry? = when (val target = device(owner, address, circuit)) {
        is mods.eln.utility.distribution.IndustrialBoardElement -> target.circuitTelemetry(circuit)
        is TelemetryDevice -> target.telemetry()
        else -> null
    }

    fun read(owner:ScadaElement,address:Long,circuit:Int):String {
        val e=device(owner,address,circuit) ?: return tr("Target unavailable or chunk unloaded")
        if(e is BreakerPanelElement) {
            val b=e.branches.getOrNull(circuit) ?: return tr("Circuit unavailable")
            return tr("Circuit %1$: %2$ V / %3$ A\nBreaker: %4$ A; %5$",circuit+1,b.load.u.toInt(),String.format(java.util.Locale.ROOT,"%.2f",b.contact.current),b.rating.toInt(),if(b.breaker.tripped)tr("Tripped") else if(b.breaker.enabled)tr("Enabled") else tr("Disabled"))
        }
        if (e is mods.eln.utility.distribution.IndustrialBoardElement) {
            val snapshot = e.circuitTelemetry(circuit) ?: return tr("Circuit unavailable")
            return tr("%1$: %2$ V / %3$ A; %4$ A, %5$", snapshot.name, e.volts(circuit).toInt(),
                String.format(java.util.Locale.ROOT, "%.2f", e.amps(circuit)), e.rating(circuit).toInt(), snapshot.state)
        }
        val (name, readings) = when (e) {
            is TransparentNodeElement -> e.label.ifEmpty { e.descriptor.name } to e.waila
            is SixNodeElement -> e.label.ifEmpty { e.sixNodeElementDescriptor.name } to e.waila.orEmpty()
            else -> return tr("Target unavailable or chunk unloaded")
        }
        val lines=readings.entries.take(4).joinToString("\n") { "${it.key}: ${it.value}" }
        return tr("%1$\n%2$",name,lines)
    }
    fun command(owner:ScadaElement,address:Long,circuit:Int,closed:Boolean):Boolean {
        if(!owner.unit.canCommand)return false
        val e=device(owner,address,circuit) ?: return false
        return commandDevice(e, circuit, closed)
    }

    /** The caller has resolved a loaded target and authorized the operator. Local protection is still authoritative. */
    internal fun commandDevice(e: Any, circuit: Int, closed: Boolean): Boolean {
        val accepted=when(e) {
            is mods.eln.sixnode.electricalbreaker.ElectricalBreakerElement -> e.setRemoteClosed(closed)
            is DistributionPoleElement -> if (e.kind.cutout) e.setRemoteFuseClosed(circuit, closed) else e.setRemoteClosed(closed)
            is mods.eln.utility.distribution.IndustrialBoardElement -> e.switch(circuit, closed)
            is RemoteSwitch -> e.setRemoteClosed(closed)
            is BreakerPanelElement->e.remoteCircuit(circuit,closed)
            is HouseServiceElement->e.setRemoteDisconnect(!closed)
            is mods.eln.utility.modular.ModularDisconnectElement->e.setClosed(closed)
            is mods.eln.utility.modular.ModularRecloserElement->e.setClosed(closed)
            is SwitchgearElement->{e.unit.setEnabled(closed);true}
            is IndustrialElement->{e.unit.setEnabled(closed);true}
            is PadTransformerElement->{e.unit.setEnabled(closed);true}
            is LoadBankElement->{e.unit.setEnabled(closed);true}
            is MotorDriveElement->{e.unit.setEnabled(closed);true}
            is mods.eln.vehicle.VehicleChargerElement->{e.setRemoteEnabled(closed);true}
            is ChargerElement->{e.unit.setEnabled(closed);true}
            is WelderElement->{e.unit.setEnabled(closed);true}
            is SurgeArresterElement->{e.unit.setEnabled(closed);true}
            else->false
        }
        if (accepted) when (e) {
            is TransparentNodeElement -> e.needPublish()
            is SixNodeElement -> e.needPublish()
        }
        return accepted
    }
}
