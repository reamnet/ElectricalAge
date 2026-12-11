package mods.eln.nuclear;

import mods.eln.misc.Direction;
import mods.eln.node.transparent.ModelHitbox;
import mods.eln.nuclear.layout.BoardLayout.Control;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.List;

final class NuclearBoardGeometry {
    static final int ORIGIN = 1;
    static final int CELLS = 6;
    static final int MAIN_CELLS = 10;
    private static final ModelHitbox[] SELECTION = new ModelHitbox[MAIN_CELLS];
    private static final ModelHitbox[] COLLISION = new ModelHitbox[MAIN_CELLS];
    private static final ModelHitbox REMOTE = ModelHitbox.fromPixels(List.of(new double[]{2, 0, 1, 13, 15, 15}));

    static {
        for (int cell = 0; cell < MAIN_CELLS; cell++) {
            int row = floor(cell) ? 0 : 1;
            int left = column(cell) * 16;
            var boxes = new ArrayList<double[]>();
            if (row == 0) {
                boxes.add(new double[]{1.4, 0, 0, 15, 2.7, 16});
                boxes.add(new double[]{2.5, 2.7, 0, 14, 16, 16});
            } else {
                boxes.add(new double[]{4, 0, 0, 13, 14.65, 16});
                boxes.add(new double[]{2.5, 0, 0, 14, 2.25, 16});
            }
            COLLISION[cell] = ModelHitbox.fromPixels(List.copyOf(boxes));
            for (Control control : Control.values()) {
                if (!controlAtCell(control, cell)) continue;
                double z = control.z - left;
                double y = control.y - row * 16;
                if (z + control.halfWidth() <= 0 || z - control.halfWidth() >= 16
                    || y + control.halfHeight() <= 0 || y - control.halfHeight() >= 16) continue;
                boxes.add(new double[]{control.front(), Math.max(0, y - control.halfHeight()), Math.max(0, z - control.halfWidth()),
                    3, Math.min(16, y + control.halfHeight()), Math.min(16, z + control.halfWidth())});
            }
            SELECTION[cell] = ModelHitbox.fromPixels(boxes);
        }
    }

    private NuclearBoardGeometry() { }

    // The six center cells keep the compact board's indices. Wings extend both ends of the base and upper rows.
    private static int column(int cell) {
        return cell < CELLS ? cell % 3 - 1 : cell % 2 == 0 ? -2 : 2;
    }

    static boolean floor(int cell) { return cell < 3 || cell == 6 || cell == 7; }

    private static boolean controlAtCell(Control control, int cell) {
        return !control.wing() || cell == (control.wingRow < 6 ? 6 : 7);
    }

    static BlockPos offset(Direction front, int cell) {
        int[] offset = {0, floor(cell) ? 0 : 1, column(cell)};
        front.rotateFromXN(offset);
        return new BlockPos(offset[0], offset[1], offset[2]);
    }

    static BlockPos at(BlockPos root, Direction front, int cell) { return root.offset(offset(front, cell)); }
    static BlockPos origin(BlockPos cellPos, Direction front, int cell) { return cellPos.subtract(offset(front, cell)); }

    static VoxelShape shape(Direction front, int cell, boolean collision, boolean board) {
        return (board ? (collision ? COLLISION[cell] : SELECTION[cell]) : REMOTE).shape(front);
    }

    static AABB bounds(BlockPos pos, Direction front, NuclearBoardContent.Device device) {
        if (!device.board()) return new AABB(pos);
        return new AABB(at(pos, front, device.main() ? 6 : 0))
            .minmax(new AABB(at(pos, front, device.main() ? 9 : CELLS - 1)));
    }

    static Control hit(Direction front, int cell, BlockHitResult hit) {
        if (hit.getDirection() != front.toEnumFacing()) return null;
        var root = origin(hit.getBlockPos(), front, cell);
        Vec3 relative = hit.getLocation().subtract(Vec3.atCenterOf(root));
        Vec3 modelZ = front.rotateFromXN(new Vec3(0, 0, 1));
        Vec3 modelX = front.rotateFromXN(new Vec3(1, 0, 0));
        double z = 8 + 16 * relative.dot(modelZ);
        double x = 8 + 16 * relative.dot(modelX);
        double y = 8 + 16 * relative.y;
        for (Control control : Control.values()) {
            if (controlAtCell(control, cell) && x <= control.front() + .01 && Math.abs(z - control.z) <= control.halfWidth() + 1e-4
                && Math.abs(y - control.y) <= control.halfHeight() + 1e-4) return control;
        }
        return null;
    }
}
