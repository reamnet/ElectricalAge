package mods.eln.node.voxel;

import com.mojang.authlib.GameProfile;
import mods.eln.Eln;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.sim.mna.component.Bipole;
import mods.eln.sim.mna.component.Resistor;
import mods.eln.sim.mna.component.VoltageSource;
import mods.eln.sixnode.electricalcable.UtilityCableDescriptor;
import mods.eln.sixnode.electricalcable.UtilityCables;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

import java.util.UUID;

/** A jacket is paid once and its colors use the same stored joints without merging their circuits. */
public final class AwgSharedBundleCase implements TestCase {
    @Override public String id() { return "awg_shared_multicore_route"; }

    @Override public void build(TestContext ctx) {
        var player = FakePlayerFactory.get(ctx.level(), new GameProfile(
            UUID.fromString("64df2010-f6e7-45e1-8769-ac6dca71a98e"), "eln_awg_multicore"));
        player.setGameMode(GameType.SURVIVAL);
        try {
            place(ctx, player, "2C 18 AWG", 0);
            place(ctx, player, "8C 20 AWG", 2);
            place(ctx, player, "8/3", 4);
            ctx.check("all industrial feeders use shared stock routing, with service and overhead placement preserved",
                wire("6/3").getUsesVoxelRouting() && wire("4/3").getUsesVoxelRouting()
                    && !wire("12/3").getUsesVoxelRouting() && !wire("Quadruplex 1/0").getUsesVoxelRouting(), "");
        } finally {
            CablePlacer.forget(player.getUUID());
        }
    }

    private static UtilityCableDescriptor wire(String size) {
        return UtilityCables.INSTANCE.getAll().stream()
            .filter(w -> w.getSizeLabel().equals(size) && !w.getMelted()).findFirst().orElseThrow();
    }

    private static void place(TestContext ctx, FakePlayer player, String size, int row) {
        UtilityCableDescriptor wire = wire(size);
        var spool = wire.newItemStack();
        wire.setRemainingLengthMeters(spool, 4.125);
        player.setItemInHand(InteractionHand.MAIN_HAND, spool);
        BlockPos start = ctx.at(2, 0, row), end = ctx.at(4, 0, row);
        click(player, start);
        var plan = RoutePlacer.plan(player.getUUID());
        ctx.check("multicore spool uses the ordinary route plan", plan != null && plan.kind == CablePlacer.ROUTE
            && RouteSync.stateOf(plan).spec() instanceof CableSpec cable && cable.utility() == wire, size);
        click(player, end);
        click(player, end);
        ctx.check("the two-meter route debits one jacket length", wire.getRemainingLengthMeters(spool) == 2.125, size);
        ctx.after(5, () -> checkPower(ctx, wire, start.above(), end.above()));
    }

    private static void click(FakePlayer player, BlockPos support) {
        Vec3 hit = Vec3.atLowerCornerOf(support).add(.5, 1, .5);
        player.snapTo(hit.x, hit.y, hit.z, 0, 90);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
            new BlockHitResult(hit, Direction.UP, support, false)));
    }

    private static void checkPower(TestContext ctx, UtilityCableDescriptor wire, BlockPos start, BlockPos end) {
        VoxelNode first = ctx.voxelAt(start), last = ctx.voxelAt(end);
        ctx.check("multicore route installed both ends", first != null && last != null, wire.name);
        if (first == null || last == null) return;
        var a = first.conductorOf(0);
        var b = last.conductorOf(0);
        ctx.check("every core has a load at each end", a != null && b != null
            && a.loads.length == wire.getConductorCount() && b.loads.length == wire.getConductorCount(), wire.name);
        if (a == null || b == null || a.loads.length < 2 || b.loads.length < 2) return;
        var supplyA = new VoltageSource("AWG first core", a.loads[0], null).setU(12);
        var supplyB = new VoltageSource("AWG second core", a.loads[1], null).setU(30);
        var loadA = new Resistor(b.loads[0], null).setR(4);
        var loadB = new Resistor(b.loads[1], null).setR(6);
        var extra = b.loads.length > 2 ? new Resistor(b.loads[2], null).setR(6) : null;
        for (var e : new Bipole[]{supplyA, supplyB, loadA, loadB, extra})
            if (e != null) Eln.simulator.addElectricalComponent(e);
        ctx.after(15, () -> {
            ctx.check("stored joints carry two independent core currents",
                Math.abs(loadA.getCurrent() - 3) < .05 && Math.abs(loadB.getCurrent() - 5) < .05
                    && (extra == null || Math.abs(extra.getCurrent()) < 1e-8),
                wire.name + " " + loadA.getCurrent() + " A and " + loadB.getCurrent() + " A");
            for (var e : new Bipole[]{supplyA, supplyB, loadA, loadB, extra}) {
                if (e == null) continue;
                Eln.simulator.removeElectricalComponent(e);
                e.breakConnection();
            }
        });
    }

    @Override public void measure(TestContext ctx) {}
}
