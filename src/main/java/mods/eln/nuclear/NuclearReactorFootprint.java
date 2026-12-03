package mods.eln.nuclear;

import mods.eln.misc.Direction;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/** The fixed Stage 04 layout, in the front-XN frame shared with EA's GhostCells. */
public final class NuclearReactorFootprint {
    public enum CellState { OWNED, UNLOADED, MISMATCH }
    public enum Recognition { FORMED, SUSPENDED, INVALID }
    public record Port(BlockPos position, Direction outward) {}

    private final BlockPos origin;
    private final Direction front;
    private final List<BlockPos> cells;

    public NuclearReactorFootprint(BlockPos origin, Direction front) {
        this.origin = Objects.requireNonNull(origin).immutable();
        this.front = Objects.requireNonNull(front);
        if (front == Direction.YN || front == Direction.YP) {
            throw new IllegalArgumentException("The reactor needs a horizontal front");
        }

        List<BlockPos> positions = new ArrayList<>(27);
        for (int x = 0; x <= 2; x++) {
            for (int y = 0; y <= 2; y++) {
                for (int z = -1; z <= 1; z++) positions.add(at(x, y, z));
            }
        }
        cells = List.copyOf(positions);
    }

    public BlockPos origin() { return origin; }
    public Direction front() { return front; }
    public List<BlockPos> cells() { return cells; }

    public BlockPos at(int x, int y, int z) {
        int[] offset = {x, y, z};
        front.rotateFromXN(offset);
        return origin.offset(offset[0], offset[1], offset[2]);
    }

    public Port waterInlet() { return new Port(at(1, 0, -1), front.left()); }
    public Port steamOutlet() { return new Port(at(1, 2, 0), Direction.YP); }
    public Port fuelInput() { return new Port(at(0, 1, -1), front); }
    public Port spentOutput() { return new Port(at(0, 1, 1), front); }

    int itemSlot(BlockPos pos, net.minecraft.core.Direction face) {
        if (face != front.toEnumFacing()) return -1;
        if (pos.equals(fuelInput().position())) return NuclearReactorInventory.FUEL;
        if (pos.equals(spentOutput().position())) return NuclearReactorInventory.SPENT;
        return -1;
    }

    /** A known broken cell takes precedence over a different cell that is temporarily unloaded. */
    public Recognition recognize(Function<BlockPos, CellState> probe) {
        boolean suspended = false;
        for (BlockPos cell : cells) {
            switch (probe.apply(cell)) {
                case MISMATCH -> { return Recognition.INVALID; }
                case UNLOADED -> suspended = true;
                case OWNED -> { }
            }
        }
        return suspended ? Recognition.SUSPENDED : Recognition.FORMED;
    }
}
