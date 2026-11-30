package mods.eln.nuclear;

import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Reload contract for a legitimately failed reactor: the ledger preserves the
 * saved partial charge and reserve, drains at most the saved residual, never
 * rearms and never awards an invented spent result. All values are abstract
 * fictional gameplay quantities.
 */
class ReactorFailedPersistenceTest {
    private static final int GRADE = 2;
    private static final int REMAINING_WORK = 1200;
    private static final int RESIDUAL_WORK = 60;

    /** Builds one documented save-format-1 compound under the {@code nuclear} key. */
    private static CompoundTag failedSave(int grade, int remainingWork, int residualWork, boolean pendingSpent) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", NuclearReactorWork.SAVE_VERSION);
        tag.putString("state", NuclearReactorState.FAILED.name());
        tag.putInt("damage", NuclearReactorWork.MAX_DAMAGE);
        tag.putInt("residual_work", residualWork);
        tag.putBoolean("pending_spent", pendingSpent);
        CompoundTag charge = new CompoundTag();
        charge.putInt(NuclearActiveCharge.GRADE, grade);
        charge.putInt(NuclearActiveCharge.REMAINING_WORK, remainingWork);
        tag.put("active_charge", charge);
        return tag;
    }

    @Test
    void failedSavePreservesGradeWorkReserveAndState() {
        CompoundTag tag = failedSave(GRADE, REMAINING_WORK, RESIDUAL_WORK, false);

        // Save format 1 writes the exact documented integer and name fields.
        assertTrue(tag.get("version") instanceof IntTag version
            && version.value() == NuclearReactorWork.SAVE_VERSION);
        assertEquals(NuclearReactorState.FAILED.name(), tag.getString("state").orElseThrow());
        assertTrue(tag.get("damage") instanceof IntTag damage
            && damage.value() == NuclearReactorWork.MAX_DAMAGE);
        assertTrue(tag.get("residual_work") instanceof IntTag residual
            && residual.value() == RESIDUAL_WORK);
        assertTrue(tag.get("pending_spent") instanceof ByteTag pending && pending.value() == 0);
        assertTrue(tag.get("active_charge") instanceof CompoundTag);

        NuclearReactorWork loaded = NuclearReactorWork.load(tag);
        assertEquals(NuclearReactorState.FAILED, loaded.state());
        assertEquals(NuclearReactorWork.MAX_DAMAGE, loaded.damage());
        assertTrue(loaded.charge().isPresent());
        assertEquals(GRADE, loaded.charge().get().grade());
        assertEquals(REMAINING_WORK, loaded.charge().get().remainingWork());
        assertEquals(REMAINING_WORK, loaded.remainingWork());
        assertEquals(RESIDUAL_WORK, loaded.residualWork());
        assertFalse(loaded.pendingSpent());
    }

    @Test
    void failedChargeDrainsAtMostSavedResidual() {
        NuclearReactorWork loaded = NuclearReactorWork.load(
            failedSave(GRADE, REMAINING_WORK, RESIDUAL_WORK, false));

        // A restored charge is disarmed: no credit before the structure is available.
        assertEquals(0, loaded.step(false, 1.0));
        assertEquals(RESIDUAL_WORK, loaded.residualWork());

        int drained = 0;
        int ticks = 0;
        while (loaded.residualWork() > 0 && ticks < 10_000) {
            int heat = loaded.step(true, 1.0);
            assertTrue(heat >= 0 && heat <= NuclearReactorWork.COOLDOWN_STEP, "tick " + ticks);
            drained += heat;
            assertTrue(loaded.residualWork() >= 0, "reserve must never go negative");
            ticks++;
        }
        assertTrue(loaded.residualWork() == 0, "drain must terminate");
        assertEquals(RESIDUAL_WORK, drained);
        assertTrue(drained <= RESIDUAL_WORK);
        assertEquals(NuclearReactorState.FAILED, loaded.state());
        assertEquals(REMAINING_WORK, loaded.remainingWork(), "reserve drain must not consume charge work");
    }

    @Test
    void failedLedgerNeverRearms() {
        NuclearReactorWork loaded = NuclearReactorWork.load(
            failedSave(GRADE, REMAINING_WORK, RESIDUAL_WORK, false));

        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            assertEquals(NuclearReactorWork.Start.REJECTED, loaded.start(grade, 1.0, true), "grade " + grade);
        }
        assertEquals(NuclearReactorState.FAILED, loaded.state());
        assertEquals(REMAINING_WORK, loaded.remainingWork());

        // Even after the saved reserve fully drains, the damage keeps it failed.
        while (loaded.residualWork() > 0) {
            loaded.step(true, 1.0);
        }
        assertEquals(NuclearReactorWork.Start.REJECTED, loaded.start(1, 1.0, true));
        assertEquals(0, loaded.step(true, 1.0));
        assertEquals(NuclearReactorState.FAILED, loaded.state());
        assertEquals(REMAINING_WORK, loaded.remainingWork());
    }

    @Test
    void failedLedgerNeverAwardsInventedSpentResult() {
        NuclearReactorWork loaded = NuclearReactorWork.load(
            failedSave(GRADE, REMAINING_WORK, RESIDUAL_WORK, false));

        assertFalse(loaded.pendingSpent());
        while (loaded.residualWork() > 0) {
            loaded.step(true, 1.0);
        }
        for (int tick = 0; tick < 5; tick++) {
            assertEquals(0, loaded.step(true, 1.0), "tick " + tick);
            assertFalse(loaded.pendingSpent(), "tick " + tick);
        }
        assertEquals(REMAINING_WORK, loaded.remainingWork(),
            "a failed ledger must not consume the charge or fabricate a spent result");
        assertFalse(loaded.pendingSpent());
    }

    @Test
    void apiDrivenFailedSaveRoundTripsPartialChargeAndReserve() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(3, 1.0, true));
        // Wet ticks build the reserve, then dry ticks latch the failed state.
        for (int tick = 0; tick < 60; tick++) {
            work.step(true, 1.0);
        }
        int dryTicks = 0;
        while (work.state() != NuclearReactorState.FAILED && dryTicks < 100) {
            work.step(true, 0.0);
            dryTicks++;
        }
        assertEquals(NuclearReactorState.FAILED, work.state(), "failure must latch within a bounded budget");
        assertEquals(NuclearReactorWork.MAX_DAMAGE, work.damage());
        assertTrue(work.charge().isPresent());
        assertTrue(work.remainingWork() > 0, "failure must leave a partial charge");
        assertTrue(work.residualWork() > 0, "failure must leave a positive reserve");
        assertFalse(work.pendingSpent());

        int grade = work.charge().get().grade();
        int remaining = work.remainingWork();
        int residual = work.residualWork();
        CompoundTag saved = work.save();
        assertEquals(NuclearReactorState.FAILED.name(), saved.getString("state").orElseThrow());

        NuclearReactorWork loaded = NuclearReactorWork.load(saved);
        assertEquals(NuclearReactorState.FAILED, loaded.state());
        assertEquals(grade, loaded.charge().get().grade());
        assertEquals(remaining, loaded.charge().get().remainingWork());
        assertEquals(residual, loaded.residualWork());
        assertFalse(loaded.pendingSpent());
    }

    @Test
    void invalidFailedSavesLatchDisabledRecovery() {
        // A pending spent result cannot ride along with a surviving charge.
        NuclearReactorWork invented = NuclearReactorWork.load(
            failedSave(GRADE, REMAINING_WORK, RESIDUAL_WORK, true));
        assertRecovered(invented);

        // Remaining work plus reserve may never exceed the charged budget.
        NuclearReactorWork overBudget = NuclearReactorWork.load(
            failedSave(1, NuclearReactorWork.WORK_PER_GRADE, NuclearReactorWork.MAX_RESIDUAL, false));
        assertRecovered(overBudget);
    }

    private static void assertRecovered(NuclearReactorWork loaded) {
        assertEquals(NuclearReactorState.FAILED, loaded.state(), "recovery latches a disabled failed state");
        assertEquals(NuclearReactorWork.MAX_DAMAGE, loaded.damage());
        assertTrue(loaded.charge().isEmpty(), "a corrupt work record must not restore a charge");
        assertEquals(0, loaded.remainingWork());
        assertEquals(0, loaded.residualWork());
        assertFalse(loaded.pendingSpent());
        assertEquals(0, loaded.step(true, 1.0));
        assertEquals(NuclearReactorWork.Start.REJECTED, loaded.start(1, 1.0, true));
    }
}
