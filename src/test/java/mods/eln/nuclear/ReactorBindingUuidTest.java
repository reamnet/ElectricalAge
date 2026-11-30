package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReactorBindingUuidTest {
    private static final int[] WORDS = {0x01020304, 0x05060708, 0x090A0B0C, 0x0D0E0F10};
    private static final UUID IDENTITY = UUIDUtil.uuidFromIntArray(WORDS);
    private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
    private static final BlockPos POSITION = new BlockPos(-20, 90, 29);

    private static CompoundTag savedBinding() {
        var binding = new NuclearReactorBinding(DIMENSION, POSITION, IDENTITY);
        return (CompoundTag) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).getOrThrow();
    }

    private static boolean parseFails(CompoundTag tag) {
        return NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, tag).isError();
    }

    @Test
    void rejectsUuidStringInPlaceOfSavedIdentity() {
        var tag = savedBinding();
        tag.put("identity", StringTag.valueOf(IDENTITY.toString()));
        assertTrue(parseFails(tag));
    }

    @Test
    void rejectsThreeWordIntArrayInPlaceOfSavedIdentity() {
        var tag = savedBinding();
        tag.put("identity", new IntArrayTag(new int[]{WORDS[0], WORDS[1], WORDS[2]}));
        assertTrue(parseFails(tag));
    }

    @Test
    void rejectsCompoundInPlaceOfSavedIdentity() {
        var tag = savedBinding();
        var compound = new CompoundTag();
        compound.putLong("MostSigBits", IDENTITY.getMostSignificantBits());
        compound.putLong("LeastSigBits", IDENTITY.getLeastSignificantBits());
        tag.put("identity", compound);
        assertTrue(parseFails(tag));
    }

    @Test
    void roundTripPreservesAllFourIdentityWords() {
        var tag = savedBinding();
        var decoded = NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(IDENTITY, decoded.identity());
        assertArrayEquals(WORDS, UUIDUtil.uuidToIntArray(decoded.identity()));
    }
}
