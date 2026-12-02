package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import com.google.gson.JsonNull;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearWasteContentsTest {
    private static final NuclearWasteContents EMPTY_LOCKER = new NuclearWasteContents(ItemStack.EMPTY);

    private static CompoundTag encode(NuclearWasteContents value) {
        return (CompoundTag) NuclearWasteContents.CODEC.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
    }

    private static NuclearWasteContents decode(CompoundTag tag) {
        return NuclearWasteContents.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
    }

    private static boolean parseFails(CompoundTag tag) {
        return NuclearWasteContents.CODEC.parse(NbtOps.INSTANCE, tag).isError();
    }

    @Test
    void emptyValueRoundTripsUnderVersionOne() {
        var saved = encode(EMPTY_LOCKER);
        assertEquals(1, NuclearWasteContents.VERSION);
        assertEquals(NuclearWasteContents.VERSION, saved.getInt("version").orElseThrow());
        var decoded = decode(saved);
        assertTrue(decoded.stack().isEmpty());
        assertEquals(EMPTY_LOCKER, decoded);
    }

    @Test
    void nullVersionIsRejected() {
        var tag = NuclearWasteContents.CODEC.encodeStart(JsonOps.INSTANCE, EMPTY_LOCKER).getOrThrow().getAsJsonObject();
        tag.add("version", JsonNull.INSTANCE);
        assertTrue(NuclearWasteContents.CODEC.parse(JsonOps.INSTANCE, tag).isError());
    }

    @Test
    void unknownVersionsAreRejected() {
        for (int version : new int[]{0, NuclearWasteContents.VERSION + 1, Integer.MAX_VALUE}) {
            var tag = encode(EMPTY_LOCKER);
            tag.putInt("version", version);
            assertTrue(parseFails(tag), "version " + version + " must be rejected");
        }
    }

    @Test
    void fractionalVersionDoesNotCoerceToOne() {
        var tag = encode(EMPTY_LOCKER);
        tag.putDouble("version", 1.5);
        assertTrue(parseFails(tag));
    }

    @Test
    void missingVersionIsRejected() {
        var tag = encode(EMPTY_LOCKER);
        tag.remove("version");
        assertTrue(parseFails(tag));
    }
}
