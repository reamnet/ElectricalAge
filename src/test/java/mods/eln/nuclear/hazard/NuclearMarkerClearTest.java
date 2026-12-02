package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearMarkerClearTest {
    @Test
    void versionOneEntriesWithoutAnActiveFieldRemainClearable() {
        var settings = new NuclearHazardSettings(true, true, 20, 100, 4);
        var data = NuclearHazardData.TYPE.factory().create(null);
        var binding = NuclearMarkerCapacityTest.binding(1);
        assertTrue(data.latch(binding, 42, settings));
        var old = (CompoundTag) NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var entry = old.getList("markers").orElseThrow().getCompound(0).orElseThrow();
        assertFalse(entry.contains("active"));
        var fromOld = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        var receipt = fromOld.receipt(binding.identity());
        fromOld.setDirty(false);
        assertTrue(fromOld.clearMarker(binding.identity()));
        assertTrue(fromOld.isDirty());
        fromOld.setDirty(false);
        assertFalse(fromOld.clearMarker(binding.identity()));
        assertFalse(fromOld.isDirty());
        var cleared = (CompoundTag) NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, fromOld).getOrThrow();
        assertFalse(cleared.getList("markers").orElseThrow().getCompound(0).orElseThrow().getBooleanOr("active", true));
        var restored = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, cleared).getOrThrow();
        assertEquals(1, restored.size());
        assertEquals(receipt, restored.receipt(binding.identity()));
        assertFalse(restored.clearMarker(binding.identity()));
        assertFalse(restored.latch(binding, 100, settings));
    }
}
