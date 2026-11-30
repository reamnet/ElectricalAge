package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReactorBindingDimensionTest {
    private static NuclearReactorBinding sampleBinding(Identifier dimension) {
        return new NuclearReactorBinding(dimension, new BlockPos(-17, 64, 231), UUID.randomUUID());
    }

    private static CompoundTag encoded(NuclearReactorBinding binding) {
        return (CompoundTag) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).getOrThrow();
    }

    @Test
    void validNonVanillaDimensionRoundTrips() {
        var dimension = Identifier.parse("eln:reactor_realm");
        var binding = sampleBinding(dimension);
        var encoded = encoded(binding);
        assertEquals(dimension.toString(), encoded.getString("dimension").orElseThrow());
        assertEquals(binding, NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    void rejectsDimensionTextThatIsNotAnIdentifier() {
        var encoded = encoded(sampleBinding(Identifier.parse("eln:reactor_realm")));
        encoded.putString("dimension", "eln:Invalid Path");
        assertTrue(NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, encoded).result().isEmpty());
    }

    @Test
    void rejectsNumericDimensionValue() {
        var encoded = encoded(sampleBinding(Identifier.parse("eln:reactor_realm")));
        encoded.putLong("dimension", 42L);
        assertTrue(NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, encoded).result().isEmpty());
    }

    @Test
    void rejectsMissingDimensionKey() {
        var encoded = encoded(sampleBinding(Identifier.parse("eln:reactor_realm")));
        encoded.remove("dimension");
        assertTrue(NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, encoded).result().isEmpty());
    }
}
