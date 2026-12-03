package mods.eln.node

import mods.eln.gui.ElnNodeMenu
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer

/** A read-only server snapshot suitable for diagnostics and an eventual SCADA integration. */
data class DeviceTelemetry(val name: String, val readings: Map<String, Double>, val state: String, val alarm: Boolean = false)

fun interface TelemetryDevice {
    fun telemetry(): DeviceTelemetry
}

/** Invoked by the native console after admission. The device still enforces its local interlocks. */
fun interface RemoteSwitch {
    fun setRemoteClosed(closed: Boolean): Boolean
}

object DeviceControl {
    fun authorizedMenu(player: ServerPlayer, pos: BlockPos, kind: Byte, slot: Int? = null): Boolean {
        val menu = player.containerMenu as? ElnNodeMenu ?: return false
        return menu.kind == kind && menu.pos == pos && (slot == null || menu.slot == slot) && menu.stillValid(player) &&
            !player.isSpectator && player.mayBuild() && player.level().mayInteract(player, pos)
    }
}
