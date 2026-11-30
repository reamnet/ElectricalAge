package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Repeated START intents must leave a live charge untouched: while a charge
 * is running the controller keeps its bound grade and budget, and after a
 * deliberate stop and full cooldown a resumed charge ignores any different
 * supplied grade.
 */
class ReactorRepeatedArmingTest {

    private static final int GRADE = 2;
    private static final double WATER = 0.25;

    private static NuclearReactorWork startOnceAndTick() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY,
            work.start(GRADE, WATER, true), "a cooled reactor with usable water must accept the first start");
        assertEquals(GRADE, work.charge().orElseThrow().grade());
        assertEquals(NuclearReactorWork.WORK_PER_GRADE * GRADE, work.remainingWork());
        assertEquals(0, work.residualWork());
        assertEquals(0, work.damage());
        assertEquals(NuclearReactorState.RUNNING, work.state());
        int heat = work.step(true, WATER);
        assertTrue(heat > 0, "a fully loaded running tick must credit heat");
        assertEquals(NuclearReactorState.RUNNING, work.state());
        return work;
    }

    private static void assertUnchanged(NuclearReactorWork work, int workBefore, int residualBefore) {
        assertEquals(workBefore, work.remainingWork(), "a rejected start must not spend the charge");
        assertEquals(residualBefore, work.residualWork(), "a rejected start must not alter the reserve");
        assertEquals(0, work.damage(), "a rejected start must not add damage");
        assertEquals(GRADE, work.charge().orElseThrow().grade(), "a rejected start must not rebind the grade");
        assertFalse(work.pendingSpent(), "a rejected start must not flag a spent assembly");
        assertEquals(NuclearReactorState.RUNNING, work.state());
    }

    @Test
    void repeatedStartsWhileRunningAreRejectedWithoutMutatingState() {
        NuclearReactorWork work = startOnceAndTick();
        int workBefore = work.remainingWork();
        int residualBefore = work.residualWork();

        Object[][] suppliedAttempts = {
            {1, WATER}, {3, WATER}, {GRADE, WATER}, {0, WATER},
            {GRADE, 0.9}, {GRADE, 0.1}, {GRADE, Double.NaN},
        };
        for (Object[] attempt : suppliedAttempts) {
            NuclearReactorWork.Start result = work.start((int) attempt[0], (double) attempt[1], true);
            assertEquals(NuclearReactorWork.Start.REJECTED, result,
                "start with supplied grade " + attempt[0] + " and water " + attempt[1] + " must be rejected");
            assertUnchanged(work, workBefore, residualBefore);
        }
        NuclearReactorWork.Start uncooled = work.start(GRADE, WATER, false);
        assertEquals(NuclearReactorWork.Start.REJECTED, uncooled, "an uncooled reactor must reject the start");
        assertUnchanged(work, workBefore, residualBefore);
    }

    @Test
    void cooledResumeKeepsTheBoundGradeEvenWhenASuppliedGradeDiffers() {
        NuclearReactorWork work = startOnceAndTick();
        int workBefore = work.remainingWork();
        work.stop();
        assertEquals(NuclearReactorState.COOLDOWN, work.state());

        // Drain the reserve at the documented cooldown step until fully cold.
        while (work.residualWork() > 0) {
            work.step(true, WATER);
        }
        assertEquals(0, work.residualWork(), "cooldown ticks must fully drain the reserve");
        assertEquals(NuclearReactorState.OFF, work.state());
        assertEquals(0, work.damage(), "cooled water must keep the controller undamaged");
        assertEquals(workBefore, work.remainingWork(), "cooling must not spend the active charge");

        NuclearReactorWork.Start resumed = work.start(1, WATER, true);
        assertEquals(NuclearReactorWork.Start.RESUMED, resumed,
            "resuming a surviving charge must not consume a new assembly");
        assertEquals(GRADE, work.charge().orElseThrow().grade(),
            "the active charge must stay bound to the original grade");
        assertEquals(workBefore, work.remainingWork());
        assertEquals(0, work.residualWork());
        assertEquals(0, work.damage());
        assertEquals(NuclearReactorState.RUNNING, work.state());
    }

    @Test
    void resumedStartStillEnforcesWaterForTheBoundGrade() {
        NuclearReactorWork work = startOnceAndTick();
        work.stop();
        while (work.residualWork() > 0) {
            work.step(true, WATER);
        }
        int workBefore = work.remainingWork();

        double lowWater = NuclearReactorWork.minimumWater(GRADE) - 0.05;
        NuclearReactorWork.Start result = work.start(3, lowWater, true);
        assertEquals(NuclearReactorWork.Start.REJECTED, result,
            "insufficient water must reject the resumed start even for a different supplied grade");
        assertEquals(workBefore, work.remainingWork());
        assertEquals(GRADE, work.charge().orElseThrow().grade());
        assertEquals(0, work.damage());
        assertEquals(NuclearReactorState.OFF, work.state());
    }
}
