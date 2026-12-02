package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NuclearMarkerCapacityTest {
    @Test
    void fullStorageProtectsTheFirstReceiptAndRejectsAnOversizedDecode() {
        var settings = new NuclearHazardSettings(true, true, 20, 100, 4);
        var data = NuclearHazardData.TYPE.factory().create(null);
        int capacity = NuclearHazardData.MAX_MARKERS;
        for (int i = 0; i < capacity; i++) assertTrue(data.latch(binding(i), i, settings));
        var first = binding(0);
        var receipt = data.receipt(first.identity());
        assertFalse(data.latch(first, 99, settings));
        assertFalse(data.latch(binding(capacity), 99, settings));
        assertEquals(receipt, data.receipt(first.identity()));
        var encoded = (CompoundTag) NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var restored = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        assertEquals(capacity, restored.size());
        assertEquals(receipt, restored.receipt(first.identity()));

        var corrupt = encoded.copy();
        var markers = corrupt.getList("markers").orElseThrow();
        markers.add(markers.get(0).copy());
        var decoded = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, corrupt);
        assertTrue(decoded.isError());
        assertTrue(decoded.result().isEmpty());
        assertEquals(capacity, encoded.getList("markers").orElseThrow().size());
        assertEquals(receipt, restored.receipt(first.identity()));
    }

    static NuclearReactorBinding binding(int i) {
        return new NuclearReactorBinding(Identifier.parse("minecraft:overworld"), new BlockPos(i, 70, 10), new UUID(0, i + 1));
    }
}
