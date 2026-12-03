package mods.eln.transparentnode.industrial

import mods.eln.sixnode.scada.DeviceRef
import mods.eln.sixnode.scada.ScadaDevices
import mods.eln.utility.BreakerPanelElement
import mods.eln.utility.DistributionPoleElement
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/** One explicitly granted computer and Console target. Stored with the block, outside the portable item data. */
class ScadaAutomation(private val console: ScadaElement) {
    private var grant: Grant? = null
    private data class Grant(val owner: UUID, val computer: Int, val target: DeviceRef, val circuit: Int)

    fun grant(operator: ServerPlayer, computer: Int): Boolean {
        if (computer < 0 || !nearConsole(operator)) return false
        val unit = console.unit
        val address = unit.targets[unit.selected]
        val circuit = unit.circuits[unit.selected]
        if (!canReach(operator, address)) return false
        val device = ScadaLink.device(console, address, circuit) ?: return false
        if (!canSwitch(device, circuit)) return false
        grant = Grant(operator.uuid, computer, DeviceRef.of(device) ?: return false, circuit)
        console.needPublish()
        return true
    }

    fun revoke(operator: ServerPlayer): Boolean {
        if (!nearConsole(operator) || grant == null) return false
        grant = null
        console.needPublish()
        return true
    }

    fun command(computer: Int, closed: Boolean): Boolean {
        val current = grant ?: return false
        val world = console.coordonate().world() as? ServerLevel ?: return false
        if (!world.server.isSameThread) return false
        val operator = world.server.playerList.getPlayer(current.owner) ?: return false
        return commandAs(operator, computer, closed)
    }

    internal fun commandAs(operator: ServerPlayer, computer: Int, closed: Boolean): Boolean {
        val current = grant ?: return false
        val address = current.target.pos.asLong()
        if (computer != current.computer || operator.uuid != current.owner || !canReach(operator, address)) return false
        val device = current.target.element(operator.level()) ?: return false
        if (!canSwitch(device, current.circuit)) return false
        return ScadaLink.command(console, address, current.circuit, closed)
    }

    private fun canSwitch(device: Any, circuit: Int): Boolean {
        if (device is mods.eln.sim.process.destruct.IBurnable && device.isBurnt) return false
        val index = if (device is BreakerPanelElement || device is DistributionPoleElement && device.kind.cutout) circuit else 0
        return ScadaDevices.contacts(device).any { it.circuit == index }
    }

    fun permitted(computer: Int): Boolean = grant?.computer == computer

    private fun nearConsole(operator: ServerPlayer): Boolean =
        operator.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(console.coordonate().pos())) <= 64 &&
            canReach(operator, console.coordonate().pos().asLong())

    private fun canReach(operator: ServerPlayer, address: Long): Boolean {
        val pos = console.coordonate().pos()
        val world = operator.level()
        if (address == Long.MIN_VALUE || console.coordonate().world() !== world ||
            operator.isSpectator || !operator.mayBuild() ||
            !operator.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) return false
        val target = BlockPos.of(address)
        return ScadaLink.loadedNode(world, pos) === console.node && world.mayInteract(operator, pos) &&
            world.mayInteract(operator, target)
    }

    fun write(t: CompoundTag) {
        val current = grant ?: return
        t.put("scadaAutomation", CompoundTag().apply {
            putString("owner", current.owner.toString())
            putInt("computer", current.computer)
            put("target", current.target.write())
            putInt("circuit", current.circuit)
        })
    }

    fun read(t: CompoundTag) {
        val tag = t.getCompoundOrEmpty("scadaAutomation")
        val owner = runCatching { UUID.fromString(tag.getStringOr("owner", "")) }.getOrNull()
        val computer = tag.getIntOr("computer", -1)
        val target = DeviceRef.read(tag.getCompoundOrEmpty("target"))
        val circuit = tag.getIntOr("circuit", -1)
        grant = if (owner != null && computer >= 0 && target != null && circuit >= 0)
            Grant(owner, computer, target, circuit) else null
    }
}
