package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The last short cooldown step must be exact: one grade-1 loaded tick
 * builds a one-unit reserve, stopping puts the reactor into COOLDOWN,
 * the first cooldown call credits exactly that one work unit, a second
 * cooldown call credits zero, and the active charge's remaining work
 * is never touched by either cooldown step.
 */
class ReactorFinalCooldownTest {
    // Grade 1 needs water >= 0.10 + 0.05 = 0.15; 1.0 keeps every tick wet.
    private static final double WATER = 1.0;

    @Test
    void drainsTheFinalResidualWorkExactlyOnce() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorState.OFF, work.state());

        // One grade-1 loaded tick builds exactly a one-unit reserve.
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(NuclearGrade.BASE, WATER, true));
        assertEquals(3, work.step(true, WATER),
            "a grade-1 loaded tick credits 4 spent - 1 retained = 3 heat work");
        assertEquals(1, work.residualWork(),
            "the one grade-1 reserve unit must be retained");
        assertEquals(NuclearReactorWork.WORK_PER_GRADE * NuclearGrade.BASE - 4,
            work.charge().orElseThrow().remainingWork(),
            "the tick consumes 4 work from the active charge");

        work.stop();
        assertEquals(NuclearReactorState.COOLDOWN, work.state(),
            "a stopped charge with residual work is cooling down");
        int chargedWork = work.charge().orElseThrow().remainingWork();

        // The first cooldown call credits exactly the one-unit reserve.
        assertEquals(1, work.step(true, WATER),
            "the final short cooldown step credits one work unit");
        assertEquals(0, work.residualWork(), "the residual must become zero");
        assertEquals(chargedWork, work.charge().orElseThrow().remainingWork(),
            "cooldown must not touch the active charge's remaining work");

        // A second cooldown call credits nothing further.
        assertEquals(0, work.step(true, WATER),
            "with an empty reserve a cooldown call credits zero");
        assertEquals(0, work.residualWork());
        assertEquals(chargedWork, work.charge().orElseThrow().remainingWork(),
            "cooldown must not touch the active charge's remaining work");
        assertEquals(NuclearReactorState.OFF, work.state(),
            "a cooled, stopped charge with no residual work is off");
        assertEquals(0, work.damage(), "a wet cooldown must not accumulate damage");
        assertEquals(false, work.pendingSpent(), "a surviving charge has no pending output");
    }
}
