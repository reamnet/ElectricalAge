package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteReloadTest {
    @Test
    void decodesOnlyTheExactStorageVersion() {
        var bin = new NuclearWasteBin(() -> true, () -> fail("Restore is silent"));
        var encoded = (CompoundTag) NuclearWasteContents.CODEC.encodeStart(NbtOps.INSTANCE, bin.contents()).getOrThrow();
        bin.restore(NuclearWasteContents.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
        assertTrue(bin.isEmpty());
        var malformed = encoded.copy();
        malformed.putString("version", "1");
        assertTrue(NuclearWasteContents.CODEC.parse(NbtOps.INSTANCE, malformed).isError());
    }
}
