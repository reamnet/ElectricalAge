package mods.eln.client.render;

import mods.eln.misc.Dimensions;
import mods.eln.node.voxel.CircuitHighlight;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Six-second donor outline and fade using NeoForge's 26.3 geometry submission event. */
public final class CircuitHighlightRender {
    private static final long SHOW_MS = 6000;
    private static final long FADE_MS = 1500;
    private static final net.minecraft.world.phys.shapes.VoxelShape OUTLINE = Shapes.box(.05, .05, .05, .95, .95, .95);
    private static List<BlockPos> positions = List.of();
    private static long expires;
    private static int dimension;

    private CircuitHighlightRender() {}

    public static void read(DataInputStream in) throws IOException {
        int dim = in.readInt();
        int count = in.readUnsignedShort();
        if (count > CircuitHighlight.MAX_POINTS) throw new IOException("Invalid highlight size");
        var points = new ArrayList<BlockPos>(count);
        for (int i = 0; i < count; i++) points.add(BlockPos.of(in.readLong()));
        dimension = dim;
        positions = List.copyOf(points);
        expires = System.currentTimeMillis() + SHOW_MS;
    }

    public static void clear() { positions = List.of(); }

    public static void submit(SubmitCustomGeometryEvent event) {
        var level = Minecraft.getInstance().level;
        long left = expires - System.currentTimeMillis();
        if (level == null || left <= 0 || positions.isEmpty() || Dimensions.id(level) != dimension) return;
        var camera = event.getLevelRenderState().cameraRenderState.pos;
        var pose = event.getPoseStack();
        int alpha = Math.clamp((int) (left * 232 / FADE_MS), 40, 232);
        for (BlockPos pos : positions) {
            pose.pushPose();
            pose.translate(pos.getX() - camera.x, pos.getY() - camera.y, pos.getZ() - camera.z);
            event.getSubmitNodeCollector().submitShapeOutline(pose, OUTLINE,
                VoxelOutline.lines(), alpha << 24 | 0xffd836, 2f, false);
            pose.popPose();
        }
    }
}
