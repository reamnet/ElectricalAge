package mods.eln.sim

import mods.eln.ElnConfig
import mods.eln.misc.Coordonate
import net.minecraft.core.particles.ColorParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/** Fictional contact-break feedback adapted from the donor's ArcFlash.kt (LGPL v3.0). */
object ContactArc {
    private const val SPARK_POWER = 300.0
    private const val FLASH_POWER = 5000.0
    private const val FAULT_RATIO = 2.0
    private const val MIN_VOLTAGE = 20.0

    enum class Kind { NONE, SPARK, FLASH }
    data class Arc(val kind: Kind, val power: Double) {
        val severity get() = if (kind == Kind.FLASH) log10(power / FLASH_POWER).coerceIn(0.0, 3.0) else 0.0
        val radius get() = (1.5 + 1.2 * severity).coerceAtMost(5.0)
    }

    fun classify(voltage: Double, current: Double, rating: Double): Arc {
        val v = abs(voltage)
        val i = abs(current)
        val power = v * i
        if (!power.isFinite() || !rating.isFinite() || v < MIN_VOLTAGE || power < SPARK_POWER) return Arc(Kind.NONE, 0.0)
        val fault = rating <= 0 || i > FAULT_RATIO * rating
        return Arc(if (fault && power >= FLASH_POWER) Kind.FLASH else Kind.SPARK, power)
    }

    @JvmStatic fun interrupt(at: Coordonate?, voltage: Double, current: Double, rating: Double) {
        if (!ElnConfig.contactArcEffects() || at == null || !at.worldExist) return
        val arc = classify(voltage, current, rating)
        if (arc.kind == Kind.NONE) return
        val level = at.world() as? ServerLevel ?: return
        val pos = at.pos()
        level.server.execute {
            if (level.chunkSource.getChunkNow(pos.x shr 4, pos.z shr 4) == null) return@execute
            val center = Vec3.atCenterOf(pos)
            val x = center.x
            val y = center.y
            val z = center.z
            if (arc.kind == Kind.SPARK) {
                val count = (4 + log10(arc.power / SPARK_POWER) * 6).toInt().coerceIn(4, 16)
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, count, .15, .15, .15, .2)
                level.playSound(null, x, y, z, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, .3f, 1.8f)
            } else {
                val severity = arc.severity
                level.sendParticles(ColorParticleOption.create(ParticleTypes.FLASH, 1f, 1f, .85f),
                    x, y, z, 1 + severity.toInt(), 0.0, 0.0, 0.0, 0.0)
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y, z, (30 + 40 * severity).toInt(), .3, .3, .3, .6)
                level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, (6 + 8 * severity).toInt(), .3, .3, .3, .02)
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS,
                    (.6 + .3 * severity).toFloat(), 1.7f)
                if (ElnConfig.contactArcDamage()) damage(level, center, arc)
            }
        }
    }

    private fun damage(level: ServerLevel, center: Vec3, arc: Arc) {
        val radius = arc.radius
        val severity = arc.severity
        val box = AABB(center, center).inflate(radius)
        for (entity in level.getEntitiesOfClass(LivingEntity::class.java, box)) {
            val distance = sqrt(entity.distanceToSqr(center.x, entity.y + entity.bbHeight / 2, center.z))
            if (distance >= radius) continue
            val near = 1 - distance / radius
            if (!entity.hurtServer(level, level.damageSources().lightningBolt(),
                    ((3 + 5 * severity).coerceAtMost(18.0) * near).toFloat())) continue
            entity.igniteForSeconds(((2 + 3 * severity).coerceAtMost(8.0) * near).toFloat())
            if (severity >= .5) {
                val blind = ((40 + 60 * severity).coerceAtMost(160.0) * near).toInt()
                if (blind >= 20) entity.addEffect(MobEffectInstance(MobEffects.BLINDNESS, blind))
            }
        }
    }
}
