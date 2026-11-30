package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Verifies the complete successful recognition scan visits the occupied footprint exactly. */
class ReactorRecognitionScanTest {
    private static final List<Direction> HORIZONTAL_FRONTS = List.of(Direction.XN, Direction.XP, Direction.ZN, Direction.ZP);
    private static final BlockPos ORIGIN = new BlockPos(31, 70, 15);

    private record Scan(Map<BlockPos, Integer> visits, NuclearReactorFootprint.Recognition result) {}

    private static Scan scan(NuclearReactorFootprint footprint, NuclearReactorFootprint.CellState lastCellState) {
        BlockPos last = footprint.cells().get(footprint.cells().size() - 1);
        Map<BlockPos, Integer> visits = new HashMap<>();
        NuclearReactorFootprint.Recognition result = footprint.recognize(pos -> {
            visits.merge(pos, 1, Integer::sum);
            return pos.equals(last) ? lastCellState : NuclearReactorFootprint.CellState.OWNED;
        });
        return new Scan(visits, result);
    }

    /** Every occupied cell is probed exactly once and no exterior cell is inspected. */
    private static void assertSingleVisitCoverage(NuclearReactorFootprint footprint, Map<BlockPos, Integer> visits) {
        Set<BlockPos> occupied = Set.copyOf(footprint.cells());
        assertEquals(occupied, new HashSet<>(visits.keySet()),
            "the scan must inspect every occupied cell and no exterior cell");
        for (BlockPos cell : occupied) {
            assertEquals(1, visits.get(cell), () -> cell + " was visited " + visits.get(cell) + " times");
        }
    }

    @Test
    void formedFootprintProbesEveryOccupiedCellExactlyOnce() {
        for (Direction front : HORIZONTAL_FRONTS) {
            var footprint = new NuclearReactorFootprint(ORIGIN, front);
            var scan = scan(footprint, NuclearReactorFootprint.CellState.OWNED);
            assertEquals(NuclearReactorFootprint.Recognition.FORMED, scan.result());
            assertSingleVisitCoverage(footprint, scan.visits());
        }
    }

    @Test
    void suspendedFootprintWithUnloadedLastCellProbesEveryOccupiedCellExactlyOnce() {
        for (Direction front : HORIZONTAL_FRONTS) {
            var footprint = new NuclearReactorFootprint(ORIGIN, front);
            var scan = scan(footprint, NuclearReactorFootprint.CellState.UNLOADED);
            assertEquals(NuclearReactorFootprint.Recognition.SUSPENDED, scan.result());
            assertSingleVisitCoverage(footprint, scan.visits());
        }
    }
}
