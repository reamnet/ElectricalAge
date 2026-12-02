package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearHazardSettingsTest {
    private static CompoundTag encoded(NuclearHazardSettings settings) {
        return (CompoundTag) NuclearHazardSettings.CODEC.encodeStart(NbtOps.INSTANCE, settings).getOrThrow();
    }

    private static void roundTrips(NuclearHazardSettings settings) {
        var tag = encoded(settings);
        assertEquals(settings, NuclearHazardSettings.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    private static void rejects(CompoundTag tag) {
        assertTrue(NuclearHazardSettings.CODEC.parse(NbtOps.INSTANCE, tag).result().isEmpty(),
            "settings should be rejected: " + tag);
    }

    @Test
    void defaultsAreOffAndRoundTripExactly() {
        var tag = encoded(NuclearHazardSettings.DEFAULT);
        assertEquals(Boolean.FALSE, tag.getBoolean("enabled").orElseThrow());
        assertEquals(Boolean.FALSE, tag.getBoolean("failure_markers").orElseThrow());
        assertEquals(20, tag.getInt("interval_ticks").orElseThrow());
        assertEquals(1000, tag.getInt("point_cap").orElseThrow());
        assertEquals(8, tag.getInt("radius_cap").orElseThrow());
        assertEquals(NuclearHazardSettings.DEFAULT,
            NuclearHazardSettings.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void acceptsBothInclusiveNumericEnds() {
        roundTrips(new NuclearHazardSettings(true, true, NuclearHazardSettings.INTERVAL_TICKS_MIN, 500, 4));
        roundTrips(new NuclearHazardSettings(true, true, NuclearHazardSettings.INTERVAL_TICKS_MAX, 500, 4));
        roundTrips(new NuclearHazardSettings(true, true, 20, NuclearHazardSettings.POINT_CAP_MIN, 4));
        roundTrips(new NuclearHazardSettings(true, true, 20, NuclearHazardSettings.POINT_CAP_MAX, 4));
        roundTrips(new NuclearHazardSettings(true, true, 20, 500, NuclearHazardSettings.RADIUS_CAP_MIN));
        roundTrips(new NuclearHazardSettings(true, true, 20, 500, NuclearHazardSettings.RADIUS_CAP_MAX));
    }

    @Test
    void rejectsEachAdjacentInvalidBound() {
        for (int interval : new int[]{NuclearHazardSettings.INTERVAL_TICKS_MIN - 1,
            NuclearHazardSettings.INTERVAL_TICKS_MAX + 1}) {
            var tag = encoded(NuclearHazardSettings.DEFAULT).copy();
            tag.putInt("interval_ticks", interval);
            rejects(tag);
        }
        for (int pointCap : new int[]{NuclearHazardSettings.POINT_CAP_MIN - 1,
            NuclearHazardSettings.POINT_CAP_MAX + 1}) {
            var tag = encoded(NuclearHazardSettings.DEFAULT).copy();
            tag.putInt("point_cap", pointCap);
            rejects(tag);
        }
        for (int radius : new int[]{NuclearHazardSettings.RADIUS_CAP_MIN - 1,
            NuclearHazardSettings.RADIUS_CAP_MAX + 1}) {
            var tag = encoded(NuclearHazardSettings.DEFAULT).copy();
            tag.putInt("radius_cap", radius);
            rejects(tag);
        }
    }

    @Test
    void rejectsCorruptNbtTypes() {
        var boolAsInt = encoded(NuclearHazardSettings.DEFAULT).copy();
        boolAsInt.putInt("enabled", 1);
        rejects(boolAsInt);

        var nonBooleanByte = encoded(NuclearHazardSettings.DEFAULT).copy();
        nonBooleanByte.putByte("failure_markers", (byte) 2);
        rejects(nonBooleanByte);

        var intAsByte = encoded(NuclearHazardSettings.DEFAULT).copy();
        intAsByte.putByte("radius_cap", (byte) 4);
        rejects(intAsByte);

        var intAsString = encoded(NuclearHazardSettings.DEFAULT).copy();
        intAsString.putString("interval_ticks", "fast");
        rejects(intAsString);

        var intAsLong = encoded(NuclearHazardSettings.DEFAULT).copy();
        intAsLong.putLong("point_cap", 500L);
        rejects(intAsLong);

        var intAsDouble = encoded(NuclearHazardSettings.DEFAULT).copy();
        intAsDouble.putDouble("interval_ticks", 150.5D);
        rejects(intAsDouble);

        var intAsNested = encoded(NuclearHazardSettings.DEFAULT).copy();
        var nested = new CompoundTag();
        nested.putInt("value", 20);
        intAsNested.put("interval_ticks", nested);
        rejects(intAsNested);
    }

    @Test
    void rejectsMissingRequiredField() {
        for (String key : new String[]{"enabled", "failure_markers", "interval_ticks", "point_cap", "radius_cap"}) {
            var tag = encoded(NuclearHazardSettings.DEFAULT).copy();
            tag.remove(key);
            rejects(tag);
        }
    }

    @Test
    void constructorEnforcesTheSameInclusiveBounds() {
        new NuclearHazardSettings(true, true, NuclearHazardSettings.INTERVAL_TICKS_MIN,
            NuclearHazardSettings.POINT_CAP_MIN, NuclearHazardSettings.RADIUS_CAP_MIN);
        new NuclearHazardSettings(true, true, NuclearHazardSettings.INTERVAL_TICKS_MAX,
            NuclearHazardSettings.POINT_CAP_MAX, NuclearHazardSettings.RADIUS_CAP_MAX);

        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            NuclearHazardSettings.INTERVAL_TICKS_MIN - 1, 500, 4));
        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            NuclearHazardSettings.INTERVAL_TICKS_MAX + 1, 500, 4));
        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            20, NuclearHazardSettings.POINT_CAP_MIN - 1, 4));
        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            20, NuclearHazardSettings.POINT_CAP_MAX + 1, 4));
        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            20, 500, NuclearHazardSettings.RADIUS_CAP_MIN - 1));
        assertThrows(IllegalArgumentException.class, () -> new NuclearHazardSettings(true, true,
            20, 500, NuclearHazardSettings.RADIUS_CAP_MAX + 1));
    }
}
