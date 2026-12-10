package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearOperationTest {
    @Test
    void manualTargetsMoveIndependentlyAndHold() {
        var controls = new NuclearOperation();
        assertFalse(controls.target(0, 30));
        assertTrue(controls.select(NuclearOperation.Mode.MANUAL));
        assertFalse(controls.target(-1, 30));
        assertFalse(controls.target(1, 101));
        assertTrue(controls.target(0, 27));
        tick(controls, 1, false, false);
        assertEquals(95, NuclearOperation.bank(controls.positions(), 0));
        assertEquals(100, NuclearOperation.bank(controls.positions(), 1));
        assertTrue(controls.hold());
        tick(controls, 20, false, false);
        assertEquals(95, NuclearOperation.bank(controls.positions(), 0));
        assertTrue(controls.target(NuclearOperation.BANKS, 27));
        tick(controls, 20, false, false);
        for (int bank = 0; bank < 4; bank++) assertEquals(27, NuclearOperation.bank(controls.positions(), bank));
        assertTrue(controls.nudge(NuclearOperation.BANKS, -100));
        tick(controls, 20, false, false);
        assertEquals(100, controls.outputPercent());
    }

    @Test
    void automaticFollowsLimitAndNativeAvailability() {
        var controls = new NuclearOperation();
        assertTrue(controls.select(NuclearOperation.Mode.AUTOMATIC));
        assertTrue(controls.demand(90));
        assertTrue(controls.limit(60));
        tick(controls, 20, true, false);
        assertEquals(NuclearOperation.Mode.AUTOMATIC, controls.mode(NuclearReactorState.RUNNING, false, 0));
        assertEquals(60, controls.outputPercent());
        for (int i = 0; i < 20; i++) controls.tick(true, false, false, 0, 0);
        assertEquals(25, controls.outputPercent());
        for (int i = 0; i < 20; i++) controls.tick(true, false, false, 1, 14);
        assertEquals(0, controls.outputPercent());
    }

    @Test
    void manualWithdrawalOwnsDemandAndReportsLimitsAfterModeSwitch() {
        var controls = new NuclearOperation();
        assertTrue(controls.select(NuclearOperation.Mode.AUTOMATIC));
        assertTrue(controls.demand(12));
        assertTrue(controls.select(NuclearOperation.Mode.MANUAL));
        assertFalse(controls.demand(5));
        assertTrue(controls.target(NuclearOperation.BANKS, 75));
        tick(controls, 5, true, false);
        assertEquals(25, controls.requestedPercent());
        assertEquals(25, controls.outputPercent());
        assertTrue(controls.target(NuclearOperation.BANKS, 0));
        tick(controls, 10, true, false);
        assertEquals(100, controls.requestedPercent());
        assertEquals(75, controls.outputPercent());
        assertTrue(controls.limit(60));
        tick(controls, 5, true, false);
        assertEquals(60, controls.outputPercent());
        controls.tick(true, false, false, 1, 13);
        assertEquals(25, controls.outputPercent());
        assertEquals(NuclearOperation.AutoLimit.STEAM, controls.automaticLimit());
        assertTrue(controls.select(NuclearOperation.Mode.AUTOMATIC));
        tick(controls, 20, true, false);
        assertEquals(12, controls.requestedPercent());
        assertEquals(12, controls.outputPercent());
    }

    @Test
    void industrialHeatTransferLimitCapsProtectedModesAndRestoresDemand() {
        var controls = new NuclearOperation();
        assertTrue(controls.select(NuclearOperation.Mode.AUTOMATIC));
        assertTrue(controls.demand(80));
        for (int i = 0; i < 20; i++) controls.tick(true, false, false, 1, 5, 22);
        assertEquals(80, controls.requestedPercent());
        assertEquals(22, controls.outputPercent());
        tick(controls, 20, true, false);
        assertEquals(80, controls.outputPercent());

        assertTrue(controls.select(NuclearOperation.Mode.MANUAL));
        assertTrue(controls.target(NuclearOperation.BANKS, 0));
        tick(controls, 20, true, false);
        controls.tick(true, false, false, 1, 5, 0);
        assertEquals(100, controls.requestedPercent());
        assertEquals(0, controls.outputPercent());
        controls.tick(true, true, true, 1, 5, 0);
        assertEquals(100, controls.outputPercent());
    }

    @Test
    void emergencyDominatesAndPersistsUntilEligibleReset() {
        var controls = new NuclearOperation();
        assertTrue(controls.select(NuclearOperation.Mode.MANUAL));
        assertTrue(controls.target(NuclearOperation.BANKS, 0));
        tick(controls, 20, true, false);
        controls.emergency(NuclearOperation.Trip.EMERGENCY_BUTTON, 0);
        assertFalse(controls.select(NuclearOperation.Mode.AUTOMATIC));
        assertFalse(controls.target(0, 0));
        assertFalse(controls.reset(false));
        var restored = NuclearOperation.load(controls.save());
        assertEquals(NuclearOperation.Mode.EMERGENCY_SHUTDOWN, restored.mode(NuclearReactorState.COOLDOWN, false, 0));
        assertEquals(NuclearOperation.Trip.EMERGENCY_BUTTON, restored.trip());
        tick(restored, 20, false, false);
        assertEquals(0, restored.outputPercent());
        assertTrue(restored.reset(true));
        assertEquals(NuclearOperation.Mode.STANDBY, restored.mode(NuclearReactorState.OFF, true, 0));
    }

    @Test
    void optionalGameRiskRaisesConcurrentWarningsAndDecays() {
        var controls = new NuclearOperation();
        controls.select(NuclearOperation.Mode.MANUAL);
        controls.target(0, 0);
        controls.target(1, 0);
        tick(controls, 120, true, false);
        assertEquals(0, controls.risk());
        tick(controls, 75, true, true);
        int alarms = controls.alarms(false, true, true, false);
        assertEquals(NuclearOperation.bit(NuclearOperation.Alarm.LOW_WATER)
            | NuclearOperation.bit(NuclearOperation.Alarm.WARNING)
            | NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL), alarms);
        controls.acknowledge(alarms);
        tick(controls, 100, false, true);
        assertEquals(0, controls.alarms(true, true, true, false));
        assertEquals(0, controls.acknowledged());
    }

    @Test
    void fractionalThrottleAndEmergencyPreservePaidWork() {
        var work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(1, 1, true));
        int heat = 0;
        for (int i = 0; i < 100; i++) heat += work.step(true, 1, 7);
        assertEquals(28, NuclearReactorWork.WORK_PER_GRADE - work.remainingWork());
        assertEquals(28, work.residualWork() + heat);
        work.stop();
        var restored = NuclearReactorWork.load(work.save());
        assertEquals(NuclearReactorState.COOLDOWN, restored.state());
        while (restored.residualWork() > 0) heat += restored.step(true, 1, 100);
        assertEquals(28, heat);
        assertFalse(restored.pendingSpent());
        assertEquals(NuclearReactorWork.WORK_PER_GRADE - 28, restored.remainingWork());
        assertEquals(NuclearReactorState.OFF, restored.state());
        assertEquals(100, NuclearOperation.bank(NuclearOperation.load(null).positions(), 0));
    }

    private static void tick(NuclearOperation controls, int count, boolean running, boolean hazards) {
        for (int i = 0; i < count; i++) controls.tick(running, hazards, false, 1, 0);
    }
}
