package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A grade-3 active charge with one fictional work unit remaining must be
 * charged exactly once: the single running tick retains the unit as
 * reserve, the cooldown drain credits it as one heat unit, and the reactor
 * commits exactly one pending spent output. After the owner acknowledges
 * that output there is no active charge, no further heat and no additional
 * output, and no new burn can start from the remainder.
 */
class ReactorFinalActiveStepTest {
    private static final int GRADE = 3;
    private static final double WATER = NuclearReactorWork.minimumWater(GRADE);

    /** A valid OFF save carrying a grade-3 active charge at one unit remaining. */
    private static CompoundTag offSaveWithOneRemainingUnit() {
        CompoundTag saved = new CompoundTag();
        saved.putInt("version", NuclearReactorWork.SAVE_VERSION);
        saved.putString("state", NuclearReactorState.parseSavedName("OFF").orElseThrow().name());
        saved.putInt("damage", 0);
        saved.putInt("residual_work", 0);
        saved.putBoolean("pending_spent", false);
        CompoundTag active = new CompoundTag();
        new NuclearActiveCharge(GRADE, 1).write(active);
        saved.put("active_charge", active);
        return saved;
    }

    @Test
    void finalActiveRemainderIsChargedOnceWithOnePendingOutput() {
        NuclearReactorWork reactor = NuclearReactorWork.load(offSaveWithOneRemainingUnit());
        assertEquals(NuclearReactorState.OFF, reactor.state());
        assertEquals(GRADE, reactor.charge().orElseThrow().grade());
        assertEquals(1, reactor.remainingWork());
        assertEquals(0, reactor.residualWork());
        assertEquals(0, reactor.damage());
        assertFalse(reactor.pendingSpent());

        // Resume the disarmed remainder without consuming another assembly.
        assertEquals(NuclearReactorWork.Start.RESUMED, reactor.start(0, WATER, true));

        // The single remaining unit is retained as reserve, not charged twice.
        int heat = reactor.step(true, WATER);
        assertEquals(0, heat);
        assertTrue(reactor.charge().isEmpty());
        assertEquals(NuclearReactorState.COOLDOWN, reactor.state());
        assertEquals(1, reactor.residualWork());
        assertTrue(reactor.pendingSpent());

        // Drain the reserve: exactly one heat unit for the whole remainder.
        while (reactor.residualWork() > 0) {
            heat += reactor.step(true, WATER);
        }
        assertEquals(1, heat);
        assertEquals(0, reactor.remainingWork());
        assertTrue(reactor.charge().isEmpty());
        assertTrue(reactor.pendingSpent());
        assertEquals(0, reactor.residualWork());
        assertEquals(0, reactor.damage());
        // A blocked remainder must not start a new burn.
        assertEquals(NuclearReactorWork.Start.REJECTED, reactor.start(GRADE, WATER, true));

        // Owner acknowledges the one pending spent output.
        reactor.acknowledgeSpent();
        assertFalse(reactor.pendingSpent());

        // No further heat and no additional output after acknowledging.
        assertEquals(0, reactor.step(true, WATER));
        assertEquals(0, reactor.step(true, 0));
        assertFalse(reactor.pendingSpent());
        assertTrue(reactor.charge().isEmpty());
        assertEquals(0, reactor.remainingWork());
        assertEquals(0, reactor.residualWork());
        assertEquals(NuclearReactorState.OFF, reactor.state());
        // No new assembly is available, so nothing can burn from the remainder.
        assertEquals(NuclearReactorWork.Start.REJECTED, reactor.start(0, WATER, true));

        // The settled state survives a save round trip without rearming.
        NuclearReactorWork reloaded = NuclearReactorWork.load(reactor.save());
        assertEquals(NuclearReactorState.OFF, reloaded.state());
        assertTrue(reloaded.charge().isEmpty());
        assertEquals(0, reloaded.remainingWork());
        assertFalse(reloaded.pendingSpent());
        assertEquals(0, reloaded.damage());
    }
}
