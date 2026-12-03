package mods.eln.node.voxel;

import mods.eln.Eln;
import mods.eln.gridnode.GridElement;
import mods.eln.misc.Dimensions;
import mods.eln.misc.LRDU;
import mods.eln.network.ElnNet;
import mods.eln.node.NodeBlockEntity;
import mods.eln.node.six.SixNodeElement;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.sim.ElectricalLoad;
import mods.eln.sixnode.electricalcable.ElectricalCableElement;
import mods.eln.sixnode.electricalcable.UtilityCableElement;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static mods.eln.i18n.I18N.tr;

/** Donor circuit survey on actual native electrical links. A voxel block may hold several unrelated circuits. */
public final class CircuitHighlight {
    public static final int MAX_POINTS = 512;
    private static final int MAX_LINKS = 8192;
    private static final int RADIUS = 48;
    private static final Map<ServerPlayer, Long> NEXT = new WeakHashMap<>();

    private record Edge(ElectricalLoad to, BlockPos block) {}

    private CircuitHighlight() {}

    public static boolean cableClick(Player player, SixNodeElement element) {
        if (!(element instanceof ElectricalCableElement || element instanceof UtilityCableElement)
            || !player.isShiftKeyDown() || !player.getMainHandItem().isEmpty()) return false;
        if (player instanceof ServerPlayer p) show(p, element.getCoordonate().pos(), element.getElectricalLoad(LRDU.Down));
        return true;
    }

    static void show(ServerPlayer player, BlockPos origin, ElectricalLoad seed) {
        var level = player.level();
        if (seed == null || player.isSpectator() || !level.mayInteract(player, origin)) return;
        long now = level.getGameTime();
        if (now < NEXT.getOrDefault(player, 0L)) return;
        NEXT.put(player, now + 12);
        var blocks = trace(player, origin, seed);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(Eln.packetCircuitHighlight);
            out.writeInt(Dimensions.id(level));
            out.writeShort(blocks.size());
            for (BlockPos block : blocks) out.writeLong(block.asLong());
        } catch (IOException ex) {
            throw new java.io.UncheckedIOException(ex);
        }
        ElnNet.sendToPlayer(player, bytes);
        player.sendOverlayMessage(Component.literal(tr("Conductors traced through %1$ loaded blocks.", blocks.size())));
    }

    static List<BlockPos> trace(ServerPlayer player, BlockPos origin, ElectricalLoad seed) {
        ServerLevel level = player.level();
        var graph = new IdentityHashMap<ElectricalLoad, List<Edge>>();
        int[] edges = {0};
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) {
            var chunk = level.getChunkSource().getChunkNow((origin.getX() >> 4) + dx, (origin.getZ() >> 4) + dz);
            if (chunk == null) continue;
            for (var be : chunk.getBlockEntities().values()) {
                if (edges[0] >= MAX_LINKS) break;
                var pos = be.getBlockPos();
                if (!(be instanceof NodeBlockEntity entity) || !admissible(player, origin, pos)) continue;
                var node = entity.getNode();
                if (node == null || node.isDestructing()) continue;
                if (node instanceof VoxelNode voxel)
                    voxel.liveLinksForDiff(link -> {
                        if (!"node".equals(link[3]) && link[1] instanceof ElectricalLoad a && link[2] instanceof ElectricalLoad b)
                            link(graph, edges, a, b, pos);
                    });
                for (var connection : node.nodeConnectionList) {
                    var other = connection.other(node);
                    if (other == null || !admissible(player, origin, other.coordonate.pos())) continue;
                    connection.forEachElectrical(edge -> link(graph, edges, edge.a(), edge.b(), pos));
                }
                if (node instanceof TransparentNode cabinet && cabinet.element instanceof GridElement grid) {
                    for (var span : grid.gridLinkList) {
                        if (!span.isConnected()) continue;
                        GridElement other = span.getOtherElement(grid);
                        if (other == null || !admissible(player, origin, other.coordonate().pos())) continue;
                        var a = grid.gridLoads(span.getTerminal(grid));
                        var b = other.gridLoads(span.getTerminal(other));
                        for (int i = 0; i < Math.min(a.size(), b.size()); i++) link(graph, edges, a.get(i), b.get(i), pos);
                    }
                }
            }
        }
        var seen = new HashSet<ElectricalLoad>();
        var points = new LinkedHashSet<BlockPos>();
        var queue = new ArrayDeque<ElectricalLoad>();
        points.add(origin);
        seen.add(seed);
        queue.add(seed);
        while (!queue.isEmpty() && points.size() < MAX_POINTS) {
            for (Edge edge : graph.getOrDefault(queue.remove(), List.of())) {
                points.add(edge.block());
                if (seen.add(edge.to())) queue.add(edge.to());
                if (points.size() == MAX_POINTS) break;
            }
        }
        return List.copyOf(points);
    }

    private static boolean admissible(ServerPlayer player, BlockPos origin, BlockPos at) {
        return at.distSqr(origin) <= RADIUS * RADIUS && player.level().mayInteract(player, at)
            && player.level().getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null;
    }

    private static void link(Map<ElectricalLoad, List<Edge>> graph, int[] edges,
                             ElectricalLoad a, ElectricalLoad b, BlockPos pos) {
        if (edges[0] >= MAX_LINKS) return;
        edges[0]++;
        graph.computeIfAbsent(a, key -> new ArrayList<>()).add(new Edge(b, pos));
        graph.computeIfAbsent(b, key -> new ArrayList<>()).add(new Edge(a, pos));
    }
}
