package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Repeated reactor stops are side-effect free; only a fresh start re-activates work. */
class ReactorRepeatedStopTest {
    @Test
    void repeatedStopsPreserveHeldChargeAndDrainResidualOnce() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            var reactor = new NuclearReactorWork();
            assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, reactor.start(grade, 1.0, true));
            assertEquals(NuclearReactorState.RUNNING, reactor.state());
            for (int tick = 0; tick < 10; tick++) {
                reactor.step(true, 1.0);
            }
            int held = reactor.remainingWork();
            int recordedResidual = reactor.residualWork();
            assertTrue(held > 0);
            assertTrue(recordedResidual > 0);

            // Repeated stops before cooling never touch the held charge or the reserve.
            for (int stop = 0; stop < 3; stop++) {
                reactor.stop();
                assertEquals(held, reactor.charge().get().remainingWork());
                assertEquals(recordedResidual, reactor.residualWork());
                assertEquals(0, reactor.damage());
                assertFalse(reactor.pendingSpent());
            }
            assertEquals(NuclearReactorState.COOLDOWN, reactor.state());

            // Stops interleaved with cooling must not drain the reserve a second time.
            int drainedTotal = 0;
            while (reactor.residualWork() > 0) {
                reactor.stop();
                reactor.stop();
                assertEquals(recordedResidual - drainedTotal, reactor.residualWork());
                int before = reactor.residualWork();
                int heat = reactor.step(true, 1.0);
                assertEquals(Math.min(NuclearReactorWork.COOLDOWN_STEP, before), heat);
                assertEquals(before - heat, reactor.residualWork());
                assertEquals(held, reactor.remainingWork());
                drainedTotal += heat;
            }
            assertEquals(recordedResidual, drainedTotal);
            assertEquals(held, reactor.remainingWork());
            assertEquals(NuclearReactorState.OFF, reactor.state());
        }
    }

    @Test
    void lateStopsLeaveOffLedgerUnchanged() {
        var reactor = new NuclearReactorWork();
        assertEquals(NuclearReactorState.OFF, reactor.state());
        for (int stop = 0; stop < 3; stop++) {
            reactor.stop();
            assertEquals(NuclearReactorState.OFF, reactor.state());
            assertTrue(reactor.charge().isEmpty());
            assertEquals(0, reactor.remainingWork());
            assertEquals(0, reactor.residualWork());
            assertEquals(0, reactor.damage());
            assertFalse(reactor.pendingSpent());
        }
    }

    @Test
    void lateStopsLeaveDamagedLedgerUnchanged() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            var reactor = new NuclearReactorWork();
            assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, reactor.start(grade, 1.0, true));
            reactor.step(true, 0.0);
            assertEquals(grade, reactor.damage());
            while (reactor.residualWork() > 0) {
                reactor.step(true, 1.0);
            }
            assertEquals(NuclearReactorState.DAMAGED, reactor.state());
            int held = reactor.remainingWork();
            assertTrue(held > 0);
            for (int stop = 0; stop < 3; stop++) {
                reactor.stop();
                assertEquals(NuclearReactorState.DAMAGED, reactor.state());
                assertEquals(held, reactor.charge().get().remainingWork());
                assertEquals(0, reactor.residualWork());
                assertEquals(grade, reactor.damage());
                assertFalse(reactor.pendingSpent());
            }
        }
    }

    @Test
    void eachStopStaysIrreversibleWithoutANewStart() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            var reactor = new NuclearReactorWork();
            assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, reactor.start(grade, 1.0, true));
            reactor.stop();
            assertFalse(reactor.charge().isEmpty());
            for (int stop = 0; stop < 3; stop++) {
                reactor.stop();
                assertNotEquals(NuclearReactorState.RUNNING, reactor.state());
            }
            while (reactor.residualWork() > 0) {
                reactor.stop();
                reactor.stop();
                reactor.step(true, 1.0);
            }
            // A stop is never undone on its own; only a fresh start re-activates the work.
            assertNotEquals(NuclearReactorState.RUNNING, reactor.state());
            assertEquals(NuclearReactorWork.Start.RESUMED, reactor.start(0, 1.0, true));
            assertEquals(NuclearReactorState.RUNNING, reactor.state());
        }
    }
}
