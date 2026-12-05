package mods.eln.transparentnode.battery

import mods.eln.node.voxel.AwgCableEdge
import mods.eln.node.voxel.AwgCablePart
import mods.eln.sim.ElectricalConnection
import mods.eln.sim.mna.component.Bipole
import mods.eln.sim.mna.state.State
import mods.eln.sim.nbt.NbtElectricalLoad
import mods.eln.transparentnode.standby.TransferContact
import java.util.function.Supplier

/** Bounded donor bank discovery, following actual connected conductors on the selected side of a shunt. */
class BatteryTerminal(name: String, val owner: Any, private val reader: Supplier<BatteryReadout>) : NbtElectricalLoad(name) {
    fun sample(): BatteryReadout = reader.get()

    companion object {
        fun connected(start: State, stop: State, exclude: Bipole): List<BatteryReadout> =
            connectedTerminals(start, stop, exclude).distinctBy { it.owner }.map { it.sample() }

        fun connectedTerminals(start: State, stop: State? = null, exclude: Bipole? = null): List<BatteryTerminal> =
            conductors(start, stop, exclude).filterIsInstance<BatteryTerminal>().take(256).toList()

        @JvmStatic
        fun hasConductorPath(start: State, destination: State): Boolean =
            conductors(start, null, null).any { it === destination }

        private fun conductors(start: State, stop: State?, exclude: Bipole?): Sequence<State> = sequence {
            val queue = ArrayDeque<State>()
            val visited = hashSetOf(start)
            if (stop != null) visited.add(stop)
            if (start.subSystem == null) return@sequence
            queue.add(start)
            while (queue.isNotEmpty()) {
                val state = queue.removeFirst()
                yield(state)
                for (edge in state.connectedComponents) {
                    if (edge === exclude || visited.size >= 2048) continue
                    val joins = when (edge) {
                        is ElectricalConnection, is AwgCablePart.ConductorJoint -> true
                        is AwgCableEdge -> edge.r < 1e8
                        is TransferContact -> edge.closed
                        else -> false
                    }
                    if (!joins) continue
                    edge as Bipole
                    val other = if (edge.aPin === state) edge.bPin else edge.aPin
                    if (other?.subSystem != null && visited.add(other)) queue.add(other)
                }
            }
        }
    }
}
