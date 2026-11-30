package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Focused defect coverage for {@link NuclearReactorFootprint#recognize} first-cell and origin failures. */
class ReactorRecognitionDefectTest {
    private final BlockPos origin = new BlockPos(31, 70, 15);
    private final NuclearReactorFootprint footprint = new NuclearReactorFootprint(origin, Direction.XN);

    @Test
    void allOwnedCellsStillForm() {
        assertTrue(footprint.cells().contains(origin));
        assertEquals(NuclearReactorFootprint.Recognition.FORMED,
            footprint.recognize(pos -> NuclearReactorFootprint.CellState.OWNED));
    }

    @Test
    void mismatchAtTheOriginInvalidatesTheFootprint() {
        // A confirmed mismatch at the controller origin must invalidate the formation even
        // though every remaining cell is owned and available.
        assertEquals(NuclearReactorFootprint.Recognition.INVALID, footprint.recognize(pos ->
            pos.equals(origin) ? NuclearReactorFootprint.CellState.MISMATCH : NuclearReactorFootprint.CellState.OWNED));
    }

    @Test
    void mismatchAtTheFirstCellWithUnavailableCellsIsInvalid() {
        // The first probed cell is a confirmed mismatch; the remaining cells are merely
        // unavailable. The mismatch must win over suspension, and the contract permits the
        // probe to short circuit and stop consulting the unavailable cells.
        BlockPos firstCell = footprint.cells().get(0);
        AtomicInteger probes = new AtomicInteger();
        assertEquals(NuclearReactorFootprint.Recognition.INVALID, footprint.recognize(pos -> {
            probes.incrementAndGet();
            if (pos.equals(firstCell)) return NuclearReactorFootprint.CellState.MISMATCH;
            return NuclearReactorFootprint.CellState.UNLOADED;
        }));
        assertTrue(probes.get() >= 1, "the first cell must actually be probed");
        assertTrue(probes.get() <= footprint.cells().size(),
            "the probe may short circuit but must never consult more cells than exist");
    }

    @Test
    void unloadedOriginWithAllOtherCellsOwnedSuspends() {
        // An unavailable origin (chunk not loaded) is not a confirmed mismatch: with every
        // other cell owned the footprint suspends instead of invalidating.
        assertEquals(NuclearReactorFootprint.Recognition.SUSPENDED, footprint.recognize(pos ->
            pos.equals(origin) ? NuclearReactorFootprint.CellState.UNLOADED : NuclearReactorFootprint.CellState.OWNED));
    }
}
