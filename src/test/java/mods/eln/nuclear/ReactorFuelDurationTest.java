package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReactorFuelDurationTest {
    @Test
    void autoAndManualRememberIndependentRefuelingPreferences() {
        var operation = new NuclearOperation();
        assertTrue(operation.autoRefuel());
        assertTrue(operation.select(NuclearOperation.Mode.MANUAL));
        assertFalse(operation.autoRefuel());
        assertTrue(operation.toggleRefuel());
        assertTrue(operation.select(NuclearOperation.Mode.AUTOMATIC));
        assertTrue(operation.toggleRefuel());
        operation = NuclearOperation.load(operation.save());
        assertFalse(operation.autoRefuel());
        assertTrue(operation.select(NuclearOperation.Mode.MANUAL));
        assertTrue(operation.autoRefuel());
    }

    @Test
    void everyGradeExhaustsAt90MinutesRatedAndScalesAtReducedOutput() {
        int[] outputs = {100, 50, 25};
        int[] expectedTicks = {108_000, 216_000, 432_000};
        for (int grade = 1; grade <= 3; grade++) {
            for (int i = 0; i < outputs.length; i++) {
                var work = new NuclearReactorWork();
                assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(grade, 1, true));
                int capacity = 432_000 * grade;
                assertEquals(capacity, work.remainingWork());
                int heat = 0;
                long paidHeat = 0;
                for (int tick = 1; tick < expectedTicks[i]; tick++) {
                    heat += work.step(true, 1, outputs[i]);
                    paidHeat += work.heatJoules();
                }
                assertTrue(work.remainingWork() > 0);
                assertEquals(0, work.completedCycles());
                heat += work.step(true, 1, outputs[i]);
                paidHeat += work.heatJoules();
                assertEquals(0, work.remainingWork());
                assertEquals(capacity, heat + work.residualWork());
                assertEquals(capacity * 2500L, paidHeat + work.residualWork() * 500L);
                assertTrue(work.pendingSpent());
                assertEquals(1, work.completedCycles());
            }
        }
    }

    @Test
    void oldPaidChargesKeepTheirJoulesThroughAnIndustrialRetrofit() {
        var work = new NuclearReactorWork();
        work.activate(2, 20, false);
        work.step(true, 1, 100);
        work = NuclearReactorWork.load(work.save());
        assertFalse(work.upgradedCharge());
        assertEquals(NuclearReactorWork.Start.RESUMED, work.activate(2, 20, true));
        int remaining = work.remainingWork();
        int storedHeat = work.residualWork() * 500;
        long releasedHeat = 0;
        while (work.remainingWork() > 0 || work.residualWork() > 0) {
            work.step(true, 1, 100);
            releasedHeat += work.heatJoules();
        }
        assertEquals(remaining * 500L + storedHeat, releasedHeat);
        work.acknowledgeSpent();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.activate(3, 20, true));
        assertTrue(NuclearReactorWork.load(work.save()).upgradedCharge());
    }

    @Test
    void lowOutputRemainderAndPaidCapacitySurviveStopEvictionAndConfigurationChange() {
        var work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(1, 1, true, 200));
        for (int i = 0; i < 24; i++) work.step(true, 1, 1);
        assertEquals(800, work.remainingWork());
        work.stop();
        for (int i = 0; i < 100; i++) assertEquals(0, work.step(false, 1, 100));
        work = NuclearReactorWork.load(work.save());
        assertEquals(0, work.step(true, 1, 100));
        assertEquals(NuclearReactorWork.Start.RESUMED, work.start(3, 1, true, 500));
        assertEquals(800, work.capacity());
        work.step(true, 1, 0);
        assertEquals(800, work.remainingWork());
        work.step(true, 1, 1);
        assertEquals(799, work.remainingWork());
        while (!work.pendingSpent()) work.step(true, 1);
        assertEquals(1, NuclearReactorWork.load(work.save()).completedCycles());
    }

    @Test
    void runtimeUsesPaidWorkAcrossGradesAndHasAnIdleIndication() {
        for (int grade = 1; grade <= 3; grade++) {
            var meter = new NuclearFuelTelemetry.Meter();
            var work = new NuclearReactorWork();
            work.start(grade, 1, true);
            int remaining = work.remainingWork();
            assertEquals(-1, meter.remainingSeconds(grade, remaining, 0));
            for (int i = 0; i < 100; i++) {
                work.step(true, 1, 25);
                meter.sample(grade, remaining - work.remainingWork());
                remaining = work.remainingWork();
            }
            assertEquals(21_595, meter.remainingSeconds(grade, remaining, 0));
            assertEquals(43_195, meter.remainingSeconds(grade, remaining, 108_000));
            meter.idle();
            assertEquals(-1, meter.remainingSeconds(grade, remaining, 108_000));
        }
    }
}
