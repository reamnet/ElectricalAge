package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Bounded Manhattan-distance sampling: pure scores, no level access, no fallback values. */
class NuclearHazardSourceTest {
    private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
    private static final BlockPos CENTER = new BlockPos(0, 64, 0);
    private static final UUID IDENTITY = UUID.fromString("00000000-0000-0000-0000-000000000123");

    private static NuclearReactorBinding binding(BlockPos position) {
        return new NuclearReactorBinding(DIMENSION, position, IDENTITY);
    }

    @Test
    void sampleAtCenterEqualsFullStrength() {
        var source = new NuclearHazardSource(binding(CENTER), 900, 8);
        assertEquals(900, source.sample(new BlockPos(0, 64, 0)));
    }

    @Test
    void sampleAtManhattanDistanceOneUsesIntegerDivision() {
        // strength 900, radius 8, distance 1 -> 900 * 8 / 9 = 800
        var source = new NuclearHazardSource(binding(CENTER), 900, 8);
        assertEquals(800, source.sample(new BlockPos(1, 64, 0)));
    }

    @Test
    void sampleAtExactlyTheRadiusFallsToOneNinth() {
        // strength 900, radius 8, distance 8 -> 900 * 1 / 9 = 100
        var source = new NuclearHazardSource(binding(CENTER), 900, 8);
        assertEquals(100, source.sample(new BlockPos(5, 64, -3)));
    }

    @Test
    void sampleAtRadiusPlusOneIsZero() {
        var source = new NuclearHazardSource(binding(CENTER), 900, 8);
        assertEquals(0, source.sample(new BlockPos(5, 64, -4)));
    }

    @Test
    void radiusZeroSamplesOnlyTheCenterBlock() {
        var source = new NuclearHazardSource(binding(CENTER), 500, 0);
        assertEquals(500, source.sample(new BlockPos(0, 64, 0)));
        assertEquals(0, source.sample(new BlockPos(1, 64, 0)));
        assertEquals(0, source.sample(new BlockPos(-1, 64, 0)));
    }

    @Test
    void strengthZeroSamplesZeroInsideRadius() {
        var source = new NuclearHazardSource(binding(CENTER), 0, 8);
        assertEquals(0, source.sample(new BlockPos(0, 64, 0)));
        assertEquals(0, source.sample(new BlockPos(3, 64, 0)));
    }

    @Test
    void farSignedCoordinatesDoNotOverflowDistance() {
        // Center and position sit at opposite int extremes: int subtraction would wrap,
        // so the true Manhattan distance (~3 * 2^31) is far outside any radius -> 0.
        var source = new NuclearHazardSource(
            binding(new BlockPos(Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE)), 900, 8);
        assertEquals(0, source.sample(new BlockPos(Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE)));
    }

    @Test
    void negativeCoordinatesUseTrueManhattanDistance() {
        // Center (-5, 63, -5), sample (-3, 64, -5): dx 2 + dy 1 + dz 0 = distance 3.
        // strength 1000, radius 4 -> 1000 * (5 - 3) / 5 = 400.
        var source = new NuclearHazardSource(binding(new BlockPos(-5, 63, -5)), 1000, 4);
        assertEquals(400, source.sample(new BlockPos(-3, 64, -5)));
    }

    @Test
    void nullBindingIsRejected() {
        assertThrows(NullPointerException.class,
            () -> new NuclearHazardSource(null, 900, 8));
    }

    @Test
    void outOfDomainStrengthIsRejectedWithoutClamping() {
        assertThrows(IllegalArgumentException.class,
            () -> new NuclearHazardSource(binding(CENTER), -1, 8));
        assertThrows(IllegalArgumentException.class,
            () -> new NuclearHazardSource(binding(CENTER), 1001, 8));
    }

    @Test
    void outOfDomainRadiusIsRejectedWithoutClamping() {
        assertThrows(IllegalArgumentException.class,
            () -> new NuclearHazardSource(binding(CENTER), 900, -1));
        assertThrows(IllegalArgumentException.class,
            () -> new NuclearHazardSource(binding(CENTER), 900, 9));
    }

    @Test
    void domainLimitsAreAccepted() {
        assertEquals(1000, new NuclearHazardSource(binding(CENTER), 1000, 8).sample(new BlockPos(0, 64, 0)));
        assertEquals(0, new NuclearHazardSource(binding(CENTER), 0, 0).sample(new BlockPos(1, 64, 0)));
    }

    @Test
    void nullSamplePositionIsRejected() {
        var source = new NuclearHazardSource(binding(CENTER), 900, 8);
        assertThrows(NullPointerException.class, () -> source.sample(null));
    }
}
