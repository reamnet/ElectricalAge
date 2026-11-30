package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Malformed binding coordinates must be rejected, never substituted with a fallback position. */
class ReactorBindingPositionTest {
    private static final Identifier DIMENSION = Identifier.parse("minecraft:overworld");
    private static final BlockPos VALID_POSITION = new BlockPos(-24, 72, -63);
    private static final UUID IDENTITY = UUID.randomUUID();

    private static CompoundTag encoded(NuclearReactorBinding binding) {
        return (CompoundTag) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).getOrThrow();
    }

    private static NuclearReactorBinding valid() {
        return new NuclearReactorBinding(DIMENSION, VALID_POSITION, IDENTITY);
    }

    @Test
    void validPositionWithNegativeXZAndPositiveYRoundTripsExactly() {
        var binding = valid();
        var decoded = NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, encoded(binding)).getOrThrow();
        assertEquals(binding, decoded);
        assertEquals(-24, decoded.position().getX());
        assertEquals(72, decoded.position().getY());
        assertEquals(-63, decoded.position().getZ());
    }

    @Test
    void wrongLengthPositionIsRejectedWithoutFallback() {
        var tag = encoded(valid());
        tag.putIntArray("position", new int[]{-24, 72});
        assertRejected(tag, "length 2");
        tag.putIntArray("position", new int[]{-24, 72, -63, 0});
        assertRejected(tag, "length 4");
    }

    @Test
    void wrongTypePositionIsRejectedWithoutFallback() {
        var tag = encoded(valid());
        tag.putString("position", "-24;72;-63");
        assertRejected(tag, "string");
    }

    @Test
    void absentPositionIsRejectedWithoutFallback() {
        var broken = encoded(valid());
        broken.remove("position");
        assertRejected(broken, "absent field");
    }

    /** The codec must fail outright; it must not decode a binding at a substituted or fallback position. */
    private static void assertRejected(CompoundTag tag, String label) {
        var decoded = NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, tag);
        assertTrue(decoded.result().isEmpty(), "malformed position must not resolve: " + label);
    }
}
