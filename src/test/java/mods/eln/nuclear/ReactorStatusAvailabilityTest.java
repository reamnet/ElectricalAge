package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReactorStatusAvailabilityTest {
    @Test
    void availableButUnformedIsNormalizedToUnavailableAndClearsTelemetry() {
        var presented = new NuclearReactorStatus(false, true, NuclearReactorState.RUNNING,
            7200, 350.0, 0.25, 40.0, 30);
        assertFalse(presented.formed());
        assertFalse(presented.available());
        assertEquals(NuclearReactorState.RUNNING, presented.state());
        assertEquals(0, presented.remainingWork());
        assertEquals(0.0, presented.shellKelvin());
        assertEquals(0.0, presented.water());
        assertEquals(0.0, presented.steamMbPerSecond());
        assertEquals(0, presented.damage());
        assertEquals(NuclearReactorStatus.unavailable(false, NuclearReactorState.RUNNING), presented);
    }

    @Test
    void normalizationSurvivesNbtRoundTrip() {
        var presented = new NuclearReactorStatus(true, true, NuclearReactorState.DAMAGED,
            2400, 293.15, 0.6, 12.5, 45);
        var tag = (CompoundTag) NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, presented).getOrThrow();
        tag.putBoolean("formed", false);
        var restored = NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        var normalized = (CompoundTag) NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, restored).getOrThrow();
        assertFalse(normalized.getBoolean("available").orElseThrow());
        assertEquals(0, normalized.getInt("work").orElseThrow());
        assertEquals(0, normalized.getInt("damage").orElseThrow());
        assertFalse(restored.formed());
        assertFalse(restored.available());
        assertEquals(NuclearReactorState.DAMAGED, restored.state());
        assertEquals(0, restored.remainingWork());
        assertEquals(0.0, restored.shellKelvin());
        assertEquals(0.0, restored.water());
        assertEquals(0.0, restored.steamMbPerSecond());
        assertEquals(0, restored.damage());
    }

    @Test
    void formedAvailableSnapshotKeepsTelemetryThroughNbtRoundTrip() {
        var status = new NuclearReactorStatus(true, true, NuclearReactorState.RUNNING,
            4800, 310.25, 0.18, 7.5, 5);
        assertTrue(status.available());
        var tag = (CompoundTag) NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, status).getOrThrow();
        assertTrue(tag.getBoolean("available").orElseThrow());
        assertEquals(4800, tag.getInt("work").orElseThrow());
        var restored = NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(status, restored);
        assertEquals(4800, restored.remainingWork());
        assertEquals(310.25, restored.shellKelvin());
        assertEquals(0.18, restored.water());
        assertEquals(7.5, restored.steamMbPerSecond());
        assertEquals(5, restored.damage());
    }

    @Test
    void sameFlagsIgnoresNumericChanges() {
        var a = new NuclearReactorStatus(true, true, NuclearReactorState.RUNNING,
            4800, 310.25, 0.18, 7.5, 5);
        var b = new NuclearReactorStatus(true, true, NuclearReactorState.RUNNING,
            1200, 350.0, 0.4, 20.0, 50);
        assertNotEquals(a, b);
        assertTrue(a.sameFlags(b));
        assertTrue(b.sameFlags(a));
    }

    @Test
    void sameFlagsDistinguishesFormedAvailableAndLifecycleChanges() {
        var baseline = new NuclearReactorStatus(true, true, NuclearReactorState.RUNNING,
            4800, 310.25, 0.18, 7.5, 5);
        var unformed = new NuclearReactorStatus(false, false, NuclearReactorState.RUNNING,
            0, 0.0, 0.0, 0.0, 0);
        var unavailable = new NuclearReactorStatus(true, false, NuclearReactorState.RUNNING,
            0, 0.0, 0.0, 0.0, 0);
        var differentState = new NuclearReactorStatus(true, true, NuclearReactorState.COOLDOWN,
            4800, 310.25, 0.18, 7.5, 5);
        assertFalse(baseline.sameFlags(unformed));
        assertFalse(baseline.sameFlags(unavailable));
        assertFalse(baseline.sameFlags(differentState));
        assertFalse(unformed.sameFlags(unavailable));
        assertFalse(unavailable.sameFlags(differentState));
    }
}
