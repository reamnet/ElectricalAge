package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorBinding;
import net.minecraft.core.BlockPos;

import java.util.Objects;

/**
 * A fictional hazard source: an immutable reactor address, an invented strength score
 * from 0 to 1,000 and a radius up to 8 blocks. Sampling is a pure integer computation
 * over Manhattan distance; it never reads or creates chunks. Cross-dimension matching
 * and loaded-cell filtering happen before a sample reaches this value object.
 */
public record NuclearHazardSource(NuclearReactorBinding binding, int strength, int radius) {
    public static final int MAX_STRENGTH = 1000;
    public static final int MAX_RADIUS = 8;

    public NuclearHazardSource {
        Objects.requireNonNull(binding, "binding must not be null");
        if (strength < 0 || strength > MAX_STRENGTH) {
            throw new IllegalArgumentException("strength must be 0..1000, was " + strength);
        }
        if (radius < 0 || radius > MAX_RADIUS) {
            throw new IllegalArgumentException("radius must be 0..8, was " + radius);
        }
    }

    /**
     * Returns 0 outside the radius; otherwise {@code strength * (radius + 1 - distance) / (radius + 1)}
     * using integer division, where distance is the Manhattan distance to the bound position.
     * Differences are widened to {@code long} so far signed coordinates cannot overflow.
     */
    public int sample(BlockPos position) {
        Objects.requireNonNull(position, "position must not be null");
        long dx = Math.abs((long) position.getX() - binding.position().getX());
        long dy = Math.abs((long) position.getY() - binding.position().getY());
        long dz = Math.abs((long) position.getZ() - binding.position().getZ());
        long distance = dx + dy + dz;
        if (distance > radius) {
            return 0;
        }
        int d = (int) distance;
        return strength * (radius + 1 - d) / (radius + 1);
    }
}
