package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearMarkerDimensionTest {
    @Test
    void dimensionRoundTripsAndAnEditedCopyCannotChangeTheOriginalReceipt() {
        var original = new NuclearFailureReceipt(NuclearMarkerCapacityTest.binding(1), 73);
        var encoded = (CompoundTag) NuclearFailureReceipt.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow();
        assertEquals(original, NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
        var edited = encoded.copy();
        edited.getCompound("binding").orElseThrow().putString("dimension", "minecraft:the_nether");
        var copied = NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, edited).getOrThrow();
        assertEquals(Identifier.parse("minecraft:the_nether"), copied.binding().dimension());
        assertNotEquals(copied.binding().dimension(), original.binding().dimension());
        assertEquals(original.eventId(), copied.eventId());
        assertEquals(original.occurredAt(), copied.occurredAt());
        assertEquals(original, NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }
}
