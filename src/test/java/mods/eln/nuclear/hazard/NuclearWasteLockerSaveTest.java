package mods.eln.nuclear.hazard;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteLockerSaveTest {
    @Test
    void nativeValueStorageRecoversAnEmptyChamberFromCorruptData() {
        assertEquals("waste", NuclearWasteLockerEntity.CONTENTS_TAG);
        var out = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
        out.store("waste", NuclearWasteContents.CODEC, NuclearWasteContents.EMPTY);
        var saved = out.buildResult();
        var encoded = saved.getCompound("waste").orElseThrow();
        assertEquals(1, encoded.getIntOr("version", 0));
        assertTrue(NuclearWasteContents.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow().stack().isEmpty());
        var corrupt = new CompoundTag();
        corrupt.putString("waste", "broken");
        assertTrue(TagValueInput.create(ProblemReporter.DISCARDING, HolderLookup.Provider.create(Stream.empty()), corrupt)
            .read("waste", NuclearWasteContents.CODEC).orElse(NuclearWasteContents.EMPTY).stack().isEmpty());
    }
}
