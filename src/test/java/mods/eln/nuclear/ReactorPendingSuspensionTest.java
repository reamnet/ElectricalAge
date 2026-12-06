package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pending spent output must survive suspension and save/reload, and must keep
 * blocking a new charge. These cases exercise the installed Stage 04 work
 * contract from {@code docs/nuclear/API.md} without a level or block entity:
 * exhaustion leaves one pending result, suspended ticks are fully inert, and a
 * suspended save/reload retains the pending result so it still rejects a start.
 */
class ReactorPendingSuspensionTest {
    private static final int GRADE = 1;
    private static final double WATER = 1.0;
    private static final int SUSPENDED_TICKS = 8;

    /** Start a short valid grade-1 charge and drain it to exhaustion. */
    private static NuclearReactorWork exhaustedCharge() {
        NuclearReactorWork work = new NuclearReactorWork();
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, work.start(GRADE, WATER, true));
        int guard = 0;
        while (work.remainingWork() > 0 && guard++ < NuclearReactorWork.DEFAULT_FUEL_TICKS) {
            work.step(true, WATER);
        }
        assertEquals(0, work.remainingWork(), "the charge must be fully exhausted");
        assertTrue(work.pendingSpent(), "an exhausted charge must leave one pending spent result");
        assertFalse(work.charge().isPresent(), "the exhausted charge must be fully consumed");
        return work;
    }

    @Test
    void suspendedTicksAfterExhaustionChangeNoDamageResidualOrPendingOutput() {
        NuclearReactorWork work = exhaustedCharge();
        int damage = work.damage();
        int residual = work.residualWork();
        NuclearReactorState suspended = work.state();
        assertFalse(work.charge().isPresent());

        for (int tick = 0; tick < SUSPENDED_TICKS; tick++) {
            assertEquals(0, work.step(false, WATER), "a suspended tick must credit no heat work");
        }

        assertEquals(damage, work.damage(), "suspension must not add damage");
        assertEquals(residual, work.residualWork(), "suspension must not drain or add residual work");
        assertEquals(suspended, work.state(), "suspension must not change the reactor state");
        assertTrue(work.pendingSpent(), "suspension must not clear the pending spent output");
        assertFalse(work.charge().isPresent(), "suspension must not start a new charge");
        assertEquals(NuclearReactorWork.Start.REJECTED, work.start(GRADE, WATER, true),
            "the pending output must still block a start while suspended");
    }

    @Test
    void pendingOutputSurvivesSaveReloadMidSuspensionAndStillBlocksStart() {
        NuclearReactorWork work = exhaustedCharge();
        // Enter suspension, then persist the suspended, pending state.
        work.step(false, WATER);
        work.step(false, WATER);
        int damage = work.damage();
        int residual = work.residualWork();
        NuclearReactorState suspended = work.state();

        CompoundTag saved = work.save();
        NuclearReactorWork reloaded = NuclearReactorWork.load(saved);

        assertEquals(damage, reloaded.damage(), "damage must survive save and reload");
        assertEquals(residual, reloaded.residualWork(), "residual work must survive save and reload");
        assertEquals(suspended, reloaded.state(), "the suspended state must survive save and reload");
        assertFalse(reloaded.charge().isPresent(), "reload must not restore or create a charge");
        assertTrue(reloaded.pendingSpent(), "the pending spent result must survive save and reload");
        assertEquals(NuclearReactorWork.Start.REJECTED, reloaded.start(GRADE, WATER, true),
            "the retained pending output must still block a new charge after reload");

        // Finish cooling so the pending output is the only thing that can block a start.
        while (reloaded.residualWork() > 0) {
            reloaded.step(true, WATER);
        }
        assertEquals(0, reloaded.residualWork());
        assertEquals(NuclearReactorWork.Start.REJECTED, reloaded.start(GRADE, WATER, true),
            "with nothing else blocking, the pending output alone must still reject a start");
        assertFalse(reloaded.charge().isPresent(), "a blocked start must not create a new charge");
        assertTrue(reloaded.pendingSpent(), "the pending output must remain after the blocked start");
    }
}
