package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stage 04 save-conflict checks against the installed work ledger.
 *
 * <p>Each case forges its own version-1 tag (independent of any other save
 * produced in this test) so the conflict under test is the only malformed
 * element: an active charge paired with a pending spent award, a RUNNING
 * record missing its active charge, or a FAILED record below the damage cap.
 * Every conflict must latch the zero-work recovery state: no heat may be
 * credited and no spent award may exist or be invented.
 */
class ReactorWorkConflictTest {
    private static CompoundTag baseTag(String state, int damage, int residual, boolean pendingSpent) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", 1);
        tag.putString("state", state);
        tag.putInt("damage", damage);
        tag.putInt("residual_work", residual);
        tag.putBoolean("pending_spent", pendingSpent);
        return tag;
    }

    private static CompoundTag activeCharge(int grade, int remainingWork) {
        CompoundTag charge = new CompoundTag();
        charge.putInt(NuclearActiveCharge.GRADE, grade);
        charge.putInt(NuclearActiveCharge.REMAINING_WORK, remainingWork);
        return charge;
    }

    private static void assertRecoveryLatches(NuclearReactorWork work, String scenario) {
        assertEquals(NuclearReactorState.FAILED, work.state(), scenario);
        assertEquals(NuclearReactorWork.MAX_DAMAGE, work.damage(), scenario);
        assertTrue(work.charge().isEmpty(), scenario);
        assertEquals(0, work.remainingWork(), scenario);
        assertEquals(0, work.residualWork(), scenario);
        assertFalse(work.pendingSpent(), scenario);

        // Zero credit: a fully watered tick and a dry tick both credit nothing.
        assertEquals(0, work.step(true, 1.25), scenario);
        assertEquals(0, work.step(true, 0.0), scenario);

        // No spent award: the conflict neither keeps nor invents an output.
        assertFalse(work.pendingSpent(), scenario);

        // No rearm: start is rejected at every grade and water level.
        assertEquals(NuclearReactorWork.Start.REJECTED,
            work.start(NuclearGrade.BASE, 1.25, true), scenario);
        assertEquals(NuclearReactorWork.Start.REJECTED,
            work.start(NuclearGrade.MAX, 0.0, true), scenario);
        assertTrue(work.charge().isEmpty(), scenario);
        assertEquals(NuclearReactorState.FAILED, work.state(), scenario);
    }

    @Test
    void rejectsActiveChargePairedWithPendingSpent() {
        // Control: the same record without the conflict loads intact.
        CompoundTag valid = baseTag("DAMAGED", 5, 0, false);
        valid.put("active_charge", activeCharge(2, 100));
        NuclearReactorWork intact = NuclearReactorWork.load(valid);
        assertTrue(intact.charge().isPresent());
        assertEquals(100, intact.remainingWork());
        assertFalse(intact.pendingSpent());

        // Conflict: the active charge coexists with a pending spent award.
        CompoundTag conflict = baseTag("DAMAGED", 5, 0, true);
        conflict.put("active_charge", activeCharge(2, 100));
        assertRecoveryLatches(NuclearReactorWork.load(conflict), "active charge + pending spent");
    }

    @Test
    void rejectsRunningRecordMissingItsActiveCharge() {
        // Control: the same record with a valid charge loads and is disarmed.
        CompoundTag valid = baseTag("RUNNING", 0, 0, false);
        valid.put("active_charge", activeCharge(1, 240));
        NuclearReactorWork intact = NuclearReactorWork.load(valid);
        assertTrue(intact.charge().isPresent());
        assertEquals(240, intact.remainingWork());

        // Conflict: RUNNING with no active charge at all.
        assertRecoveryLatches(NuclearReactorWork.load(baseTag("RUNNING", 0, 0, false)),
            "RUNNING missing active charge");
    }

    @Test
    void rejectsFailedRecordBelowDamageCap() {
        // Control: FAILED at the damage cap is a legitimate record.
        NuclearReactorWork intact = NuclearReactorWork.load(baseTag("FAILED", 100, 0, false));
        assertEquals(NuclearReactorState.FAILED, intact.state());
        assertEquals(NuclearReactorWork.MAX_DAMAGE, intact.damage());

        // Conflict: FAILED while damage is still below the cap.
        assertRecoveryLatches(NuclearReactorWork.load(baseTag("FAILED", 5, 0, false)),
            "FAILED below damage cap");
    }
}
