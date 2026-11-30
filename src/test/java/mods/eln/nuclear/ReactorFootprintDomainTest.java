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
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Exact occupied-domain check for the Stage 04 reactor footprint in the front-XN frame.
 * In the XN frame the EA front-XN transform is the identity, so the fixed 3x3x3 frame
 * (x: 0..2, y: 0..2, z: -1..1) must occupy exactly the independently computed world
 * box around a nonzero negative origin, with no relative cell duplicated or omitted.
 */
class ReactorFootprintDomainTest {
    private static final List<BlockPos> NEGATIVE_ORIGINS = List.of(
        new BlockPos(-7, -3, -5),
        new BlockPos(-1, -1, -1),
        new BlockPos(-1234, -56, -99));

    /** Independently computed world bounds of the fixed 3 (X) x 3 (Y) x 3 (Z) frame. */
    private record Bounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        static Bounds forOrigin(BlockPos origin) {
            return new Bounds(origin.getX(), origin.getX() + 2,
                origin.getY(), origin.getY() + 2,
                origin.getZ() - 1, origin.getZ() + 1);
        }

        Set<BlockPos> domain() {
            Set<BlockPos> cells = new HashSet<>();
            for (int x = minX; x <= maxX; x++)
                for (int y = minY; y <= maxY; y++)
                    for (int z = minZ; z <= maxZ; z++)
                        cells.add(new BlockPos(x, y, z));
            return cells;
        }
    }

    @Test
    void occupiedSetMatchesIndependentlyComputedWorldBoundsForXN() {
        for (BlockPos origin : NEGATIVE_ORIGINS) {
            NuclearReactorFootprint footprint = new NuclearReactorFootprint(origin, Direction.XN);
            Bounds bounds = Bounds.forOrigin(origin);
            Set<BlockPos> occupied = new HashSet<>(footprint.cells());

            assertEquals(27, footprint.cells().size());
            assertEquals(27, occupied.size(), "duplicate world positions must not appear for " + origin);
            assertEquals(bounds.domain(), occupied, "occupied set must equal the independent world box for " + origin);
            assertEquals(origin, footprint.origin());
            assertTrue(occupied.contains(origin), "the controller cell at the origin must be occupied");
        }
    }

    @Test
    void everyRelativeCellAppearsExactlyOnce() {
        for (BlockPos origin : NEGATIVE_ORIGINS) {
            NuclearReactorFootprint footprint = new NuclearReactorFootprint(origin, Direction.XN);
            Map<BlockPos, Integer> counts = new HashMap<>();
            for (BlockPos cell : footprint.cells()) {
                counts.merge(cell, 1, Integer::sum);
            }

            assertEquals(27, counts.size(), "exactly 27 distinct occupied cells expected for " + origin);
            for (int x = 0; x <= 2; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = -1; z <= 1; z++) {
                        BlockPos expected = origin.offset(x, y, z);
                        assertEquals(1, counts.get(expected),
                            "relative cell (" + x + ", " + y + ", " + z + ") must be occupied exactly once");
                    }
                }
            }
        }
    }

    @Test
    void noPortSitsAtTheOrigin() {
        for (BlockPos origin : NEGATIVE_ORIGINS) {
            NuclearReactorFootprint footprint = new NuclearReactorFootprint(origin, Direction.XN);
            Set<BlockPos> occupied = new HashSet<>(footprint.cells());
            for (NuclearReactorFootprint.Port port :
                 new NuclearReactorFootprint.Port[]{footprint.waterInlet(), footprint.steamOutlet()}) {
                assertNotEquals(origin, port.position(), "a port must never occupy the origin cell");
                assertTrue(occupied.contains(port.position()),
                    "port at " + port.position() + " must be an occupied cell of the footprint");
            }
        }
    }
}
