package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Grade-2 reserve ledger at the 180-unit cap, measured through the Stage 04
 * work bridge ({@link NuclearReactorWork}). Every running tick must debit
 * exactly the credited heat plus the newly retained reserve, and every
 * cooldown step must debit at most {@link NuclearReactorWork#COOLDOWN_STEP}
 * work.
 */
class ReactorReserveLimitTest {
    private static final int GRADE = 2;
    // Well above minimumWater(2) = 0.20, so no tick is ever dry.
    private static final double WATER = 1.0;

    private static NuclearReactorWork startedGrade2() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(GRADE, WATER, true));
        assertEquals(NuclearReactorWork.WORK_PER_GRADE * GRADE, work.remainingWork());
        assertEquals(0, work.residualWork());
        assertEquals(NuclearReactorState.RUNNING, work.state());
        return work;
    }

    /**
     * Advances running ticks until the reserve reaches {@code target}, below
     * the cap, verifying the exact grade-2 split on every tick: up to
     * {@code 4 x grade} work spent, up to {@code grade} retained as reserve,
     * and a debit of exactly heat plus retained reserve.
     */
    private static void runUntilResidual(NuclearReactorWork work, int target) {
        while (work.residualWork() < target) {
            int remainingBefore = work.remainingWork();
            int residualBefore = work.residualWork();
            int heat = work.step(true, WATER);
            int retained = work.residualWork() - residualBefore;
            int debit = remainingBefore - work.remainingWork();
            assertEquals(GRADE, retained, "a running grade-2 tick retains up to the grade");
            assertEquals(GRADE * 4, debit, "a running grade-2 tick spends up to 4 per grade");
            assertEquals(GRADE * 4 - GRADE, heat, "the remainder of the debit is credited heat");
            assertEquals(heat + retained, debit,
                "each step must debit exactly the heat plus the newly retained reserve");
        }
        assertEquals(target, work.residualWork());
    }

    @Test
    void tickJustBeforeTheCapRetainsOnlyTheRoomUnderTheCap() {
        assertEquals(180, NuclearReactorWork.MAX_RESIDUAL, "the reserve cap is 180 units");
        NuclearReactorWork work = startedGrade2();
        runUntilResidual(work, 178);
        // 178 retained means 89 running ticks of 8 work each were debited.
        assertEquals(NuclearReactorWork.WORK_PER_GRADE * GRADE - 89 * GRADE * 4, work.remainingWork());

        int remainingBefore = work.remainingWork();
        int heat = work.step(true, WATER);
        int retained = work.residualWork() - 178;
        int debit = remainingBefore - work.remainingWork();

        assertEquals(2, retained, "only the room under the cap can be retained");
        assertEquals(6, heat, "the pre-cap tick credits the unretained portion as heat");
        assertEquals(NuclearReactorWork.MAX_RESIDUAL, work.residualWork(), "the reserve lands exactly on the cap");
        assertEquals(heat + retained, debit, "the tick debits exactly heat plus newly retained reserve");
        assertEquals(NuclearReactorState.RUNNING, work.state());
    }

    @Test
    void ticksAtAndJustAfterTheCapCreditTheWholeDebitAsHeat() {
        NuclearReactorWork work = startedGrade2();
        runUntilResidual(work, 178);
        work.step(true, WATER);
        assertEquals(NuclearReactorWork.MAX_RESIDUAL, work.residualWork());

        for (int tick = 1; tick <= 2; tick++) {
            int remainingBefore = work.remainingWork();
            int heat = work.step(true, WATER);
            int debit = remainingBefore - work.remainingWork();
            assertEquals(GRADE * 4, debit, "even at the cap the tick still spends up to 4 per grade");
            assertEquals(NuclearReactorWork.MAX_RESIDUAL, work.residualWork(),
                "no reserve room remains, so the reserve does not grow");
            assertEquals(heat, debit, "with no room to retain, the debit is credited fully as heat");
            assertEquals(GRADE * 4, heat, "the heat credit at the cap is the full grade-2 spend");
        }
        assertEquals(NuclearReactorWork.MAX_RESIDUAL, work.residualWork());
        assertEquals(NuclearReactorState.RUNNING, work.state());
    }

    @Test
    void everyCooldownStepDebitsAtMostThreeWork() {
        NuclearReactorWork work = startedGrade2();
        runUntilResidual(work, 178);
        work.step(true, WATER);
        assertEquals(NuclearReactorWork.MAX_RESIDUAL, work.residualWork());
        work.stop();
        assertEquals(NuclearReactorState.COOLDOWN, work.state());

        int steps = 0;
        while (work.residualWork() > 0) {
            int residualBefore = work.residualWork();
            int heat = work.step(true, WATER);
            int debit = residualBefore - work.residualWork();
            assertTrue(debit <= NuclearReactorWork.COOLDOWN_STEP,
                "a cooldown step must debit at most three work");
            assertEquals(heat, debit, "the cooldown debit is exactly the credited heat");
            assertEquals(NuclearReactorWork.COOLDOWN_STEP, heat, "a full cooldown step credits 3");
            steps++;
        }
        assertEquals(NuclearReactorWork.MAX_RESIDUAL / NuclearReactorWork.COOLDOWN_STEP, steps);
        assertEquals(0, work.residualWork(), "the reserve drains to zero");
        assertEquals(NuclearReactorState.OFF, work.state());
    }
}
