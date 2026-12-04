package mods.eln.transparentnode.battery

import mods.eln.transparentnode.fan.FanElement
import mods.eln.transparentnode.industrial.ScadaLink
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

internal object BatteryFanCooling {
    /** Only powered, aligned fans in direct, loaded line of sight can improve convection. */
    fun at(world: ServerLevel, battery: BlockPos): Double {
        val target = Vec3.atCenterOf(battery)
        var best = 0.0
        for (direction in Direction.Plane.HORIZONTAL) for (distance in 1..6) {
            val from = battery.relative(direction, distance)
            val fan = (ScadaLink.loadedNode(world, from) as? mods.eln.node.transparent.TransparentNode)?.element as? FanElement
                ?: continue
            if (!fan.enabled || fan.front.toEnumFacing() != direction.opposite ||
                kotlin.math.abs(fan.load.u) !in fan.type.volts * .8..fan.type.volts * 1.2 || distance >= fan.type.airflowRange) continue
            val center = Vec3.atCenterOf(from).add(0.0, fan.type.centerY, 0.0)
            val origin = center.add(Vec3.atLowerCornerOf(direction.opposite.unitVec3i).scale(.52))
            val hit = world.clip(ClipContext(origin, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()))
            if (hit.type == HitResult.Type.MISS || hit.blockPos == battery) {
                best = maxOf(best, 2.0 * fan.rotor.speed * (1.0 - distance / fan.type.airflowRange))
            }
        }
        return best
    }
}
