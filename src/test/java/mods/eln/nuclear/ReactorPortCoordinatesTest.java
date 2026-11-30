package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Exact steam geometry and water outward normals for all four horizontal facings. */
class ReactorPortCoordinatesTest {

    /** Independent expectation derived from the front-XN frame, not from the code under test. */
    private record PortExpectation(BlockPos steam, BlockPos water, Direction waterOutward) {
    }

    private static final BlockPos ORIGIN = new BlockPos(11, 63, -19);

    private static final Map<Direction, PortExpectation> EXPECTED = Map.of(
        Direction.XN, new PortExpectation(ORIGIN.offset(1, 2, 0), ORIGIN.offset(1, 0, -1), Direction.ZN),
        Direction.XP, new PortExpectation(ORIGIN.offset(-1, 2, 0), ORIGIN.offset(-1, 0, 1), Direction.ZP),
        Direction.ZN, new PortExpectation(ORIGIN.offset(0, 2, 1), ORIGIN.offset(1, 0, 1), Direction.XP),
        Direction.ZP, new PortExpectation(ORIGIN.offset(0, 2, -1), ORIGIN.offset(-1, 0, -1), Direction.XN));

    @Test
    void steamSitsOneCellAboveTheFootprintAndWaterPointsOutwardInEveryRotation() {
        assertEquals(4, EXPECTED.size());
        for (var entry : EXPECTED.entrySet()) {
            Direction front = entry.getKey();
            PortExpectation expected = entry.getValue();
            NuclearReactorFootprint footprint = new NuclearReactorFootprint(ORIGIN, front);
            HashSet<BlockPos> occupied = new HashSet<>(footprint.cells());
            NuclearReactorFootprint.Port steam = footprint.steamOutlet();
            NuclearReactorFootprint.Port water = footprint.waterInlet();

            // The top steam cell is exactly one cell higher than the footprint cell it stands on.
            BlockPos cellBelow = footprint.at(1, 1, 0);
            assertTrue(occupied.contains(cellBelow), "cell below the steam port must be owned: " + front);
            assertEquals(expected.steam(), steam.position(), "steam position for " + front);
            assertEquals(cellBelow.offset(0, 1, 0), steam.position(),
                "steam must be one cell higher than the footprint in " + front);
            assertEquals(Direction.YP, steam.outward(), "steam outward for " + front);

            // The water inlet keeps the exact per-facing position and outward face.
            assertEquals(expected.water(), water.position(), "water position for " + front);
            assertEquals(expected.waterOutward(), water.outward(), "water outward for " + front);

            // Both ports are occupied cells and their outward faces open onto the free exterior.
            assertTrue(occupied.contains(steam.position()), "steam port must be an owned cell: " + front);
            assertTrue(occupied.contains(water.position()), "water port must be an owned cell: " + front);
            assertFalse(occupied.contains(steam.position().relative(steam.outward().toEnumFacing())),
                "steam outward face must be exterior: " + front);
            assertFalse(occupied.contains(water.position().relative(water.outward().toEnumFacing())),
                "water outward face must be exterior: " + front);
        }
    }
}
