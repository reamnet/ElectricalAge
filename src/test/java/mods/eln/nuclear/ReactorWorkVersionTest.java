package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Old or unknown save versions latch the zero-work FAILED recovery state instead of loading. */
class ReactorWorkVersionTest {
    /** Fresh RUNNING save with an active charge plus retained reserve, exactly as a loaded tick leaves it. */
    private static CompoundTag validRunningSave() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(2, 0.20, true, 600));
        assertEquals(6, work.step(true, 0.20));
        CompoundTag tag = work.save();
        assertEquals("RUNNING", tag.getString("state").orElseThrow());
        assertEquals(1, tag.getInt("version").orElseThrow());
        assertEquals(2, tag.getInt("residual_work").orElseThrow());
        assertTrue(tag.getCompound("active_charge").isPresent());
        tag.remove("charge_capacity");
        tag.remove("fractional_work");
        tag.remove("completed_cycles");
        return tag;
    }

    private static void assertRecovered(NuclearReactorWork restored) {
        assertEquals(NuclearReactorState.FAILED, restored.state());
        assertEquals(0, restored.remainingWork());
        assertEquals(0, restored.residualWork());
        assertFalse(restored.pendingSpent());
        assertTrue(restored.charge().isEmpty());
    }

    @Test
    void exactVersionOneSaveStillLoads() {
        NuclearReactorWork restored = NuclearReactorWork.load(validRunningSave());
        assertEquals(4792, restored.remainingWork());
        assertEquals(2, restored.residualWork());
        assertFalse(restored.pendingSpent());
        assertTrue(restored.charge().isPresent());
        assertEquals(2, restored.charge().get().grade());
    }

    @Test
    void rejectsZeroVersion() {
        CompoundTag tag = validRunningSave();
        tag.putInt("version", 0);
        assertRecovered(NuclearReactorWork.load(tag));
    }

    @Test
    void rejectsFutureVersion() {
        CompoundTag tag = validRunningSave();
        tag.putInt("version", 2);
        assertRecovered(NuclearReactorWork.load(tag));
    }

    @Test
    void rejectsNonIntegerVersion() {
        CompoundTag tag = validRunningSave();
        tag.putLong("version", 1L);
        assertRecovered(NuclearReactorWork.load(tag));
    }

    @Test
    void rejectsMissingVersion() {
        CompoundTag tag = validRunningSave();
        tag.remove("version");
        assertRecovered(NuclearReactorWork.load(tag));
    }
}
