package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A recoverable dry trip at grade 2: damage latches, but the active charge survives and rearm resumes it. */
class ReactorDryRecoveryTest {
    private static final double GRADE_2_WATER = NuclearReactorWork.minimumWater(2);
    private static final double COOLDOWN_WATER = GRADE_2_WATER + 0.05;

    @Test
    void dryTripPreservesChargeAndSettlesDamaged() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(2, GRADE_2_WATER, true));
        assertEquals(NuclearReactorState.RUNNING, work.state());

        // Run grade 2 briefly with enough water; work drains and a small residual builds.
        for (int i = 0; i < 2; i++) {
            assertTrue(work.step(true, GRADE_2_WATER) > 0);
        }
        assertEquals(NuclearReactorState.RUNNING, work.state());
        int workBeforeDry = work.remainingWork();

        // One dry active tick still burns work, then trips the reactor with one grade of damage.
        assertTrue(work.step(true, 0.0) > 0);
        assertEquals(2, work.damage(), "a grade 2 dry trip adds one grade of damage");
        int workAfterDry = work.remainingWork();
        assertTrue(workAfterDry < workBeforeDry, "the dry tick must still burn work");
        assertTrue(work.charge().isPresent(), "the active charge must survive the dry trip");
        assertEquals(2, work.charge().get().grade());

        // Wet cooldown credits the residual and adds no further damage.
        while (work.state() == NuclearReactorState.COOLDOWN) {
            work.step(true, COOLDOWN_WATER);
        }
        assertEquals(0, work.residualWork());
        assertEquals(2, work.damage(), "damage must persist through cooling");
        assertEquals(workAfterDry, work.remainingWork(), "cooldown must not burn further work");
        assertEquals(2, work.charge().get().grade(), "the active grade must survive cooldown");
        assertEquals(NuclearReactorState.DAMAGED, work.state(), "state must settle at DAMAGED, not FAILED");

        // Intentional rearm resumes the existing charge without consuming a new assembly.
        assertEquals(NuclearReactorWork.Start.RESUMED, work.start(2, COOLDOWN_WATER, true));
        assertEquals(NuclearReactorState.RUNNING, work.state());
        assertEquals(workAfterDry, work.remainingWork(), "rearm must not consume a new assembly");
    }

    @Test
    void damagedWorkSurvivesSaveRoundTrip() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(2, GRADE_2_WATER, true));
        work.step(true, GRADE_2_WATER);
        assertTrue(work.step(true, 0.0) > 0);
        while (work.state() == NuclearReactorState.COOLDOWN) {
            work.step(true, COOLDOWN_WATER);
        }
        assertEquals(NuclearReactorState.DAMAGED, work.state());

        NuclearReactorWork restored = NuclearReactorWork.load(work.save());
        assertEquals(2, restored.damage(), "damage must persist across a save/load cycle");
        assertEquals(work.remainingWork(), restored.remainingWork());
        assertEquals(2, restored.charge().get().grade());
        assertEquals(NuclearReactorState.DAMAGED, restored.state());
    }
}
