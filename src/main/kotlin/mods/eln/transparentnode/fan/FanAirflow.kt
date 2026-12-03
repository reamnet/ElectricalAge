package mods.eln.transparentnode.fan

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.entity.EntityTypeTest
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt

internal object FanAirflow {
    private const val SPREAD = .17
    private const val MAX_ENTITIES = 48
    private const val RESPONSE_PER_SECOND = 9.0
    private val living = EntityTypeTest.forClass<Entity, LivingEntity>(LivingEntity::class.java)

    data class Profile(val radius: Double, val range: Double, val maxSpeed: Double)

    fun push(world: ServerLevel, exit: Vec3, direction: Vec3, profile: Profile, speed: Double, elapsed: Double) {
        val end = exit.add(direction.scale(profile.range))
        val outerRadius = profile.radius + profile.range * SPREAD
        val box = AABB(exit, end).inflate(
            outerRadius * (1.0 - abs(direction.x)),
            outerRadius * (1.0 - abs(direction.y)),
            outerRadius * (1.0 - abs(direction.z)),
        )
        val entities = ArrayList<LivingEntity>()
        world.getEntities(living, box, { true }, entities, MAX_ENTITIES)
        val response = 1.0 - exp(-RESPONSE_PER_SECOND * elapsed.coerceIn(0.0, .1))
        for (entity in entities) {
            if (!entity.isAlive || entity.isSpectator || entity.isPassenger || entity.noPhysics) continue
            if (entity is ServerPlayer && entity.abilities.flying) continue

            val center = entity.boundingBox.center
            val depth = center.subtract(exit).dot(direction)
            if (depth <= 0 || depth >= profile.range) continue
            val flowAxis = exit.add(direction.scale(depth))
            val bounds = entity.boundingBox
            val target = Vec3(
                flowAxis.x.coerceIn(bounds.minX, bounds.maxX),
                flowAxis.y.coerceIn(bounds.minY, bounds.maxY),
                flowAxis.z.coerceIn(bounds.minZ, bounds.maxZ),
            )
            val radial = target.subtract(flowAxis)
            val radius = profile.radius + depth * SPREAD
            val offset = sqrt(radial.lengthSqr())
            if (offset >= radius) continue

            // Start the ray on the disk that produced this stream of air.
            val origin = exit.add(radial.scale(profile.radius / radius))
            if (obstructed(world, entity, origin, target)) continue
            val falloff = (1.0 - depth / profile.range) * (1.0 - offset / radius)
            val limit = profile.maxSpeed * speed * speed * falloff
            val acceleration = (limit - entity.deltaMovement.dot(direction)) * response
            if (acceleration <= 0) continue
            entity.push(direction.scale(acceleration.coerceAtMost(limit * response)))
            if (entity is ServerPlayer) entity.syncVelocity = true
        }
    }

    private fun obstructed(world: ServerLevel, entity: LivingEntity, start: Vec3, end: Vec3): Boolean {
        val collision = CollisionContext.of(entity)
        return BlockGetter.traverseBlocks<Boolean, CollisionContext>(start, end, collision, { context, pos ->
            val chunk = world.chunkSource.getChunkNow(pos.x shr 4, pos.z shr 4)
            if (chunk == null) true
            else if (chunk.getBlockState(pos).getCollisionShape(world, pos, context).clip(start, end, pos) != null) true
            else null
        }, { false })
    }
}
