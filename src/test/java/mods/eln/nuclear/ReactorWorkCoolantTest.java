package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Nonfinite coolant readings at the work-transition boundary: NaN and both
 * infinities must reject startup and be treated as dry while a charge is
 * active. Each scenario runs on its own separate ledger so no shared state
 * can mask a rejection.
 */
class ReactorWorkCoolantTest {

    private static final double[] NONFINITE = {
        Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY
    };

    /** A reading that satisfies the minimum water requirement for every grade. */
    private static final double FULL_WATER = 1.0;

    @Test
    void rejectsStartupForNaNAndBothInfinitiesOnSeparateLedgers() {
        for (double water : NONFINITE) {
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                NuclearReactorWork work = new NuclearReactorWork();
                assertEquals(NuclearReactorWork.Start.REJECTED, work.start(grade, water, true),
                    "grade " + grade + " must reject water reading " + water);
            }
        }
    }

    @Test
    void rejectedStartsRemainColdAndUnconsumed() {
        for (double water : NONFINITE) {
            NuclearReactorWork work = new NuclearReactorWork();
            // REJECTED, not CONSUME_ASSEMBLY: the caller never shrinks its input.
            assertEquals(NuclearReactorWork.Start.REJECTED, work.start(NuclearGrade.BASE, water, true));
            assertEquals(NuclearReactorState.OFF, work.state());
            assertTrue(work.charge().isEmpty(), "no assembly may be consumed");
            assertEquals(0, work.remainingWork());
            assertEquals(0, work.residualWork());
            assertEquals(0, work.damage());
            assertFalse(work.pendingSpent());
        }
    }

    @Test
    void uncooledLoadedMachineRejectsStartupEvenWithFullWaterReading() {
        // Fresh machine, not cooled.
        NuclearReactorWork fresh = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.REJECTED, fresh.start(NuclearGrade.BASE, FULL_WATER, false));
        assertEquals(NuclearReactorState.OFF, fresh.state());
        assertTrue(fresh.charge().isEmpty());
        assertEquals(0, fresh.damage());

        // Loaded (resuming) machine with an active charge, not cooled.
        NuclearReactorWork loaded = new NuclearReactorWork();
        int grade = 2;
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, loaded.start(grade, 0.6, true));
        int expectedRemaining = NuclearReactorWork.WORK_PER_GRADE * grade;
        assertEquals(expectedRemaining, loaded.remainingWork());
        loaded.stop();

        assertEquals(NuclearReactorWork.Start.REJECTED, loaded.start(grade, FULL_WATER, false),
            "an uncooled machine rejects startup regardless of a full water reading");
        assertEquals(NuclearReactorState.OFF, loaded.state());
        assertEquals(expectedRemaining, loaded.remainingWork(), "the loaded charge must survive unchanged");
        assertEquals(0, loaded.damage());
        assertFalse(loaded.pendingSpent());
    }

    @Test
    void nonfiniteReadingsAreTreatedAsDryDuringActiveWorkOnSeparateLedgers() {
        for (double water : NONFINITE) {
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                NuclearReactorWork work = new NuclearReactorWork();
                assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY,
                    work.start(grade, 0.5, true), "finite start must succeed");

                int heat = work.step(true, water);
                // The tick's heat bookkeeping still applies: 4*grade spent, grade retained.
                assertEquals(3 * grade, heat, "dry tick for grade " + grade + " with reading " + water);
                // But the reading is dry: damage grows and the machine stops running.
                assertEquals(grade, work.damage());
                assertNotEquals(NuclearReactorState.RUNNING, work.state());
                assertFalse(work.pendingSpent());
                assertTrue(work.charge().isPresent(), "the partially spent charge must survive the dry tick");

                // A following dry cooldown tick keeps heating and damaging.
                int cooldownHeat = work.step(true, water);
                assertEquals(grade, cooldownHeat, "cooldown draws the retained reserve of grade " + grade);
                assertEquals(2 * grade, work.damage());
                assertNotEquals(NuclearReactorState.RUNNING, work.state());
            }
        }
    }
}
