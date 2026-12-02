package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorBinding;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class NuclearHazardsTest {
    private static final NuclearHazardSettings SETTINGS = new NuclearHazardSettings(true, true, 20, 25, 4);

    @Test
    void addsOnlyTheProtectedRemainderAndEnforcesTheCurrentCap() {
        assertEquals(new NuclearExposure(15),
            NuclearHazards.nextExposure(new NuclearExposure(10), 8, new NuclearProtection(3), SETTINGS));
        assertEquals(new NuclearExposure(25),
            NuclearHazards.nextExposure(new NuclearExposure(24), 8, new NuclearProtection(0), SETTINGS));
        assertEquals(new NuclearExposure(25),
            NuclearHazards.nextExposure(new NuclearExposure(90), 0, new NuclearProtection(0), SETTINGS));
    }

    @Test
    void decaysOnlyOnAnEffectiveZeroSampleAndNeverUnderflows() {
        assertEquals(new NuclearExposure(9),
            NuclearHazards.nextExposure(new NuclearExposure(10), 8, new NuclearProtection(8), SETTINGS));
        assertEquals(new NuclearExposure(0),
            NuclearHazards.nextExposure(new NuclearExposure(0), 0, new NuclearProtection(0), SETTINGS));
    }

    @Test
    void savedFailureReceiptStillSuppressesDuplicates() {
        var binding = new NuclearReactorBinding(Identifier.withDefaultNamespace("overworld"),
            new BlockPos(1, 64, 2), new UUID(2, 3));
        var data = NuclearHazardData.TYPE.factory().create(null);
        assertTrue(data.latch(binding, 40, SETTINGS));
        assertFalse(data.latch(binding, 42, SETTINGS));
        var saved = NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var restored = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertFalse(restored.latch(binding, 99, SETTINGS));
        assertEquals(1, restored.size());
        assertEquals(new NuclearFailureReceipt(binding, 40), restored.receipt(binding.identity()));
    }
}
