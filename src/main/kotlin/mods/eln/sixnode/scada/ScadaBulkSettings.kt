package mods.eln.sixnode.scada

import mods.eln.network.ClientValues
import mods.eln.sixnode.protection.OvercurrentRelayElement
import mods.eln.sixnode.protection.OvercurrentRelayLogic
import mods.eln.sixnode.protection.TripCurve
import mods.eln.transparentnode.standby.AtsElement
import mods.eln.utility.BreakerPanelElement
import net.minecraft.nbt.CompoundTag

/** The donor bulk-apply rule, restricted to explicit links of the same type and validated configuration fields. */
internal object ScadaBulkSettings {
    fun capture(element: Any): CompoundTag? = when (element) {
        is BreakerPanelElement -> CompoundTag().apply {
            putIntArray("on", element.branches.map { it.onHour }.toIntArray())
            putIntArray("off", element.branches.map { it.offHour }.toIntArray())
        }
        is AtsElement -> element.unit.control.let { control -> CompoundTag().apply {
            putDouble("tolerance", control.tolerance)
            putDouble("transfer", control.transferDelay)
            putDouble("retransfer", control.retransferDelay)
        } }
        is OvercurrentRelayElement -> element.logic.let { relay -> CompoundTag().apply {
            putDouble("pickup", relay.pickup)
            putDouble("tms", relay.tms)
            putDouble("instant", relay.instantaneous)
            putDouble("delay", relay.recloseDelay)
            putInt("curve", relay.curve.ordinal)
            putInt("shots", relay.recloseShots)
        } }
        else -> null
    }

    fun apply(target: Any, tag: CompoundTag): Boolean = when (target) {
        is BreakerPanelElement -> {
            val on = tag.getIntArray("on").orElse(null)
            val off = tag.getIntArray("off").orElse(null)
            if (on == null || off == null || on.size != target.branches.size || off.size != on.size ||
                on.any { it !in -1..23 } || off.any { it !in -1..23 }) false
            else {
                target.branches.forEachIndexed { i, branch -> branch.setSchedule(on[i], off[i]) }
                target.needPublish()
                true
            }
        }
        // The ATS menu's configure action also resets the controller. Bulk copy changes only its timing and window.
        is AtsElement -> target.unit.control.configure(tag.getDoubleOr("tolerance", Double.NaN),
            tag.getDoubleOr("transfer", Double.NaN), tag.getDoubleOr("retransfer", Double.NaN)).also {
            if (it) target.needPublish()
        }
        is OvercurrentRelayElement -> {
            val relay = target.logic
            relay.pickup = ClientValues.clamp(tag.getDoubleOr("pickup", Double.NaN), 0.0, OvercurrentRelayElement.MAX_PICKUP, relay.pickup)
            relay.tms = ClientValues.clamp(tag.getDoubleOr("tms", Double.NaN), .01, 10.0, relay.tms)
            val instant = ClientValues.clamp(tag.getDoubleOr("instant", Double.NaN), 0.0, 50.0, relay.instantaneous)
            relay.instantaneous = if (instant < 1.5) 0.0 else instant
            relay.recloseDelay = ClientValues.clamp(tag.getDoubleOr("delay", Double.NaN), .2, 120.0, relay.recloseDelay)
            relay.curve = TripCurve.entries.getOrElse(tag.getIntOr("curve", -1)) { relay.curve }
            relay.recloseShots = tag.getIntOr("shots", relay.recloseShots).coerceIn(0, OvercurrentRelayLogic.MAX_SHOTS)
            target.needPublish()
            true
        }
        else -> false
    }
}
