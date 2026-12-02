package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearFailureReceiptTest {
    private static final UUID IDENTITY = UUIDUtil.uuidFromIntArray(new int[]{0x11223344, 0x55667788, 0x99AABBCC, 0xDDEEFF00});
    private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
    private static final BlockPos POSITION = new BlockPos(14, 64, -9);
    private static final long TICK = 987_654_321L;

    private static NuclearReactorBinding address() {
        return new NuclearReactorBinding(DIMENSION, POSITION, IDENTITY);
    }

    private static NuclearFailureReceipt receipt(long occurredAt) {
        return new NuclearFailureReceipt(address(), occurredAt);
    }

    private static CompoundTag savedReceipt(NuclearFailureReceipt value) {
        return (CompoundTag) NuclearFailureReceipt.CODEC.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
    }

    private static boolean parseFails(CompoundTag tag) {
        return NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, tag).isError();
    }

    @Test
    void roundTripPreservesBindingAndTick() {
        var valid = receipt(TICK);
        var tag = savedReceipt(valid);
        assertTrue(tag.contains("binding"));
        assertTrue(tag.contains("occurred_at"));
        assertEquals(TICK, tag.getLong("occurred_at").orElseThrow());
        assertEquals("minecraft:overworld", tag.getCompound("binding").orElseThrow().getString("dimension").orElseThrow());
        var decoded = NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(valid, decoded);
        assertEquals(IDENTITY, decoded.eventId());
    }

    @Test
    void acceptsBothInclusiveTickBounds() {
        for (long tick : new long[]{0L, Long.MAX_VALUE}) {
            var value = receipt(tick);
            assertEquals(value, NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, savedReceipt(value)).getOrThrow());
        }
    }

    @Test
    void decodedEventIdIsStableForTheIdenticalRecord() {
        var valid = receipt(TICK);
        var tag = savedReceipt(valid);
        var first = NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        var second = NuclearFailureReceipt.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(IDENTITY, valid.eventId());
        assertEquals(valid.eventId(), first.eventId());
        assertEquals(first.eventId(), second.eventId());
    }

    @Test
    void rejectsNegativeTickAtTheCodecBoundary() {
        var valid = savedReceipt(receipt(TICK));
        assertTrue(valid.contains("occurred_at"));
        var invalid = valid.copy();
        invalid.putLong("occurred_at", -1L);
        assertTrue(parseFails(invalid));
    }

    @Test
    void rejectsNumbersThatCannotBeRepresentedAsATick() {
        var valid = savedReceipt(receipt(TICK));
        for (double tick : new double[]{0.5, Double.MAX_VALUE, Double.NaN}) {
            var invalid = valid.copy();
            invalid.putDouble("occurred_at", tick);
            assertTrue(parseFails(invalid));
        }
    }

    @Test
    void rejectsNegativeTickInTheConstructor() {
        assertThrows(IllegalArgumentException.class, () -> new NuclearFailureReceipt(address(), -1L));
    }

    @Test
    void rejectsNullBinding() {
        assertThrows(NullPointerException.class, () -> new NuclearFailureReceipt(null, TICK));
    }

    @Test
    void rejectsGenuinelyMalformedNestedDimension() {
        var valid = savedReceipt(receipt(TICK));
        var nested = valid.getCompound("binding").orElseThrow();
        assertTrue(nested.getString("dimension").isPresent());
        var invalid = valid.copy();
        invalid.getCompound("binding").orElseThrow().putString("dimension", "Invalid Dimension");
        assertTrue(parseFails(invalid));
    }
}
