package mods.eln.nuclear;

import com.google.gson.JsonParser;
import mods.eln.Eln;
import mods.eln.misc.Direction;
import mods.eln.misc.Obj3D;
import mods.eln.node.transparent.ModelHitbox;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class NuclearGeometry {
    private static final ModelHitbox START = ModelHitbox.fromPixels(java.util.List.of(new double[]{.5, 5.8, 3.8, 2.4, 8.2, 6.2}));
    private static final ModelHitbox STOP = ModelHitbox.fromPixels(java.util.List.of(new double[]{.5, 5.8, 9.8, 2.4, 8.2, 12.2}));

    private NuclearGeometry() {}

    static Direction front(BlockState state) {
        return Direction.fromIntMinecraftSide(state.getValue(BlockStateProperties.HORIZONTAL_FACING).get3DDataValue());
    }

    static Obj3D model(String key) { return Objects.requireNonNull(Eln.obj.getObj(key), key); }

    static ModelHitbox panel(boolean console) { return console ? Panels.CONSOLE : Panels.ANNUNCIATOR; }

    private static final class Panels {
        static final ModelHitbox CONSOLE = Objects.requireNonNull(ModelHitbox.of(model("nuclearcontrolpanel")));
        static final ModelHitbox ANNUNCIATOR = Objects.requireNonNull(ModelHitbox.of(model("nuclearannunciator")));
    }

    static NuclearReactorControls.Action button(BlockState state, BlockHitResult hit) {
        var facing = front(state);
        if (hit.getDirection() != facing.toEnumFacing()) return null;
        var point = hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getBlockPos()));
        if (START.shape(facing).bounds().inflate(1e-6).contains(point)) return NuclearReactorControls.Action.START;
        if (STOP.shape(facing).bounds().inflate(1e-6).contains(point)) return NuclearReactorControls.Action.STOP;
        return null;
    }

    static AABB bounds(NuclearReactorFootprint footprint) {
        return footprint.cells().stream().map(AABB::new).reduce(AABB::minmax).orElseThrow();
    }

    static VoxelShape housing(Direction front, BlockPos worldOffset, boolean collision) {
        var box = worldOffset == null ? null : Housing.CELLS.get(front).get(worldOffset);
        return box == null ? Shapes.block() : collision ? box.collision(front) : box.shape(front);
    }

    private static final class Housing {
        static final Map<Direction, Map<BlockPos, ModelHitbox>> CELLS = load();

        private static Map<Direction, Map<BlockPos, ModelHitbox>> load() {
            var all = new EnumMap<Direction, Map<BlockPos, ModelHitbox>>(Direction.class);
            String path = "/assets/eln/model/nuclearreactor/nuclear_reactor_cells.json";
            try (var input = new InputStreamReader(Objects.requireNonNull(NuclearGeometry.class.getResourceAsStream(path), path),
                StandardCharsets.UTF_8)) {
                var cells = JsonParser.parseReader(input).getAsJsonObject().getAsJsonArray("cells");
                for (var direction : Direction.values()) {
                    if (direction == Direction.YN || direction == Direction.YP) continue;
                    var footprint = new NuclearReactorFootprint(BlockPos.ZERO, direction);
                    var rotated = new HashMap<BlockPos, ModelHitbox>();
                    for (var element : cells) {
                        var cell = element.getAsJsonObject();
                        var offset = cell.getAsJsonArray("offset");
                        var pos = footprint.at(offset.get(0).getAsInt(), offset.get(1).getAsInt(), offset.get(2).getAsInt());
                        var boxes = new ArrayList<double[]>();
                        for (var coords : cell.getAsJsonArray("boxes")) {
                            var values = coords.getAsJsonArray();
                            double[] b = new double[6];
                            for (int i = 0; i < b.length; i++) b[i] = values.get(i).getAsDouble();
                            boxes.add(b);
                        }
                        if (rotated.put(pos, ModelHitbox.fromPixels(boxes)) != null) {
                            throw new IllegalStateException("Duplicate reactor geometry at " + pos);
                        }
                    }
                    if (!rotated.keySet().equals(java.util.Set.copyOf(footprint.cells()))) {
                        throw new IllegalStateException("Reactor geometry does not match its footprint");
                    }
                    all.put(direction, Map.copyOf(rotated));
                }
                return all;
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read reactor cell geometry", e);
            }
        }
    }
}
