package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearExposureTest {
    @Test
    void positiveControlsAtBoundsRoundTrip() {
        for (int points : new int[]{0, 1, 1000}) {
            NuclearExposure exposure = new NuclearExposure(points);
            CompoundTag tag = exposure.write();
            assertTrue(tag.get(NuclearExposure.VERSION) instanceof IntTag,
                "version must be stored as an exact NBT integer");
            assertTrue(tag.get(NuclearExposure.POINTS) instanceof IntTag,
                "points must be stored as an exact NBT integer");
            assertEquals(1, tag.getInt(NuclearExposure.VERSION).orElseThrow());
            assertEquals(points, tag.getInt(NuclearExposure.POINTS).orElseThrow());
            assertEquals(Optional.of(exposure), NuclearExposure.read(tag),
                "points should round trip: " + points);
        }
    }

    @Test
    void constructorRejectsOutOfRangePoints() {
        assertThrows(IllegalArgumentException.class, () -> new NuclearExposure(-1));
        assertThrows(IllegalArgumentException.class, () -> new NuclearExposure(1001));
        assertThrows(IllegalArgumentException.class, () -> new NuclearExposure(Integer.MIN_VALUE));
        assertThrows(IllegalArgumentException.class, () -> new NuclearExposure(Integer.MAX_VALUE));
    }

    @Test
    void readRejectsVersionsOtherThanOne() {
        CompoundTag base = new NuclearExposure(42).write();
        CompoundTag version0 = base.copy();
        version0.putInt(NuclearExposure.VERSION, 0);
        assertTrue(NuclearExposure.read(version0).isEmpty(), "version 0 should not parse");
        CompoundTag version2 = base.copy();
        version2.putInt(NuclearExposure.VERSION, 2);
        assertTrue(NuclearExposure.read(version2).isEmpty(), "version 2 should not parse");
    }

    @Test
    void readRejectsMissingFields() {
        assertTrue(NuclearExposure.read(new CompoundTag()).isEmpty());
        assertTrue(NuclearExposure.read(null).isEmpty());
        CompoundTag pointsOnly = new CompoundTag();
        pointsOnly.putInt(NuclearExposure.POINTS, 7);
        assertTrue(NuclearExposure.read(pointsOnly).isEmpty());
        CompoundTag versionOnly = new CompoundTag();
        versionOnly.putInt(NuclearExposure.VERSION, 1);
        assertTrue(NuclearExposure.read(versionOnly).isEmpty());
    }

    @Test
    void readRejectsWrongPointsTypes() {
        CompoundTag base = new NuclearExposure(7).write();
        CompoundTag pointsAsString = base.copy();
        pointsAsString.putString(NuclearExposure.POINTS, "7");
        assertTrue(NuclearExposure.read(pointsAsString).isEmpty());
        CompoundTag pointsAsDouble = base.copy();
        pointsAsDouble.putDouble(NuclearExposure.POINTS, 7.0D);
        assertTrue(NuclearExposure.read(pointsAsDouble).isEmpty());
        CompoundTag pointsAsLong = base.copy();
        pointsAsLong.putLong(NuclearExposure.POINTS, 7L);
        assertTrue(NuclearExposure.read(pointsAsLong).isEmpty());
    }

    @Test
    void readRejectsOutOfRangePoints() {
        CompoundTag base = new NuclearExposure(7).write();
        CompoundTag negative = base.copy();
        negative.putInt(NuclearExposure.POINTS, -1);
        assertTrue(NuclearExposure.read(negative).isEmpty(), "-1 should not parse");
        CompoundTag overflow = base.copy();
        overflow.putInt(NuclearExposure.POINTS, 1001);
        assertTrue(NuclearExposure.read(overflow).isEmpty(), "1001 should not parse");
    }

    @Test
    void readKeepsValidTagUntouchedByMutationCopies() {
        NuclearExposure exposure = new NuclearExposure(500);
        CompoundTag base = exposure.write();
        CompoundTag mutated = base.copy();
        mutated.putInt(NuclearExposure.POINTS, -1);
        assertTrue(NuclearExposure.read(mutated).isEmpty());
        assertEquals(Optional.of(exposure), NuclearExposure.read(base),
            "the original encoded tag must survive the copy mutation");
    }
}
