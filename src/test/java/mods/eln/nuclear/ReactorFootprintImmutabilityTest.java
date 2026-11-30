package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReactorFootprintImmutabilityTest {
    private static final BlockPos MUTATED = new BlockPos(1000, -60, 42);

    @Test
    void originCellsAndPortsIgnoreMutationOfTheSuppliedOrigin() {
        for (Direction front : List.of(Direction.XN, Direction.ZP)) {
            BlockPos.MutableBlockPos mutableOrigin = new BlockPos.MutableBlockPos(31, 70, 15);
            var footprint = new NuclearReactorFootprint(mutableOrigin, front);

            var originBefore = footprint.origin();
            List<BlockPos> cellsBefore = List.copyOf(footprint.cells());
            var waterInletBefore = footprint.waterInlet();
            var steamOutletBefore = footprint.steamOutlet();

            mutableOrigin.set(MUTATED.getX(), MUTATED.getY(), MUTATED.getZ());

            assertNotSame(mutableOrigin, footprint.origin());
            assertEquals(originBefore, footprint.origin());
            assertEquals(new BlockPos(31, 70, 15), footprint.origin());
            assertEquals(front, footprint.front());
            assertEquals(cellsBefore, footprint.cells());
            assertEquals(27, cellsBefore.size());
            for (BlockPos cell : cellsBefore) {
                assertNotSame(mutableOrigin, cell);
                assertNotEquals(MUTATED, cell);
            }
            assertEquals(waterInletBefore, footprint.waterInlet());
            assertEquals(steamOutletBefore, footprint.steamOutlet());
            assertNotEquals(MUTATED, footprint.waterInlet().position());
            assertNotEquals(MUTATED, footprint.steamOutlet().position());
        }
    }

    @Test
    void cellListRejectsMutation() {
        var footprint = new NuclearReactorFootprint(new BlockPos(31, 70, 15), Direction.XN);
        List<BlockPos> cells = footprint.cells();
        assertThrows(UnsupportedOperationException.class, () -> cells.add(BlockPos.ZERO));
        assertThrows(UnsupportedOperationException.class, () -> cells.set(0, BlockPos.ZERO));
        assertThrows(UnsupportedOperationException.class, () -> cells.remove(0));
        var iterator = cells.iterator();
        iterator.next();
        assertThrows(UnsupportedOperationException.class, iterator::remove);
        assertEquals(27, footprint.cells().size());
    }
}
