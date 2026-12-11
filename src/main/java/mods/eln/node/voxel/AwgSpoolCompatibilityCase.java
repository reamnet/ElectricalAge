package mods.eln.node.voxel;

import mods.eln.Eln;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.generic.ItemNbt;
import mods.eln.network.ServerPacketHandler;
import mods.eln.sixnode.electricalcable.UtilityCableDescriptor;
import mods.eln.sixnode.electricalcable.UtilityCableMaterial;
import mods.eln.sixnode.electricalcable.UtilityCables;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;

public final class AwgSpoolCompatibilityCase implements TestCase {
    @Override public String id() { return "awg_spool_placement_modes"; }
    @Override public int width() { return 10; }
    @Override public int height() { return 5; }
    @Override public int depth() { return 10; }
    @Override public int floorDepth() { return 10; }

    @Override public void build(TestContext ctx) {
        // This fixture changes game mode and item settings; keep the harness's shared player untouched.
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(ctx.level(), new com.mojang.authlib.GameProfile(
            java.util.UUID.fromString("1eb093ac-44c0-48d1-8a24-a8a36674b263"), "eln_awg_modes"));
        player.setGameMode(GameType.SURVIVAL);
        var wires = UtilityCables.INSTANCE.getAll().stream().filter(AwgCablePart::supportsSpool).toList();
        ctx.check("all 70 single-conductor variants use native profiles", wires.size() == 70, "count=" + wires.size());
        try {
            for (var wire : wires) {
                var spool = savedSpool(wire);
                var before = ItemNbt.get(spool).copy();
                player.setItemInHand(InteractionHand.MAIN_HAND, spool);
                var supply = KitSupply.held(player);
                ctx.check("saved spool settings preserve identity and use the official cable plan",
                    supply != null && supply.spec() instanceof CableSpec cable && cable.utility() == wire && RoutePlacer.of(supply) == CablePlacer.ROUTE
                        && before.equals(ItemNbt.get(spool)) && wire.getRemainingLengthMeters(spool) == 4.125, wire.name);
            }
            var wire = wires.getFirst();
            var spool = savedSpool(wire);
            player.setItemInHand(InteractionHand.MAIN_HAND, spool);
            var before = ItemNbt.get(spool).copy();
            var packet = retiredModePacket(wire.parentItemDamage, 1);
            player.setPos(Vec3.atCenterOf(ctx.at(2, 1, 1)));
            click(player, ctx.at(2, 0, 1));
            var plan = RoutePlacer.plan(player.getUUID());
            ctx.check("saved spool starts an official route", plan != null && plan.kind == CablePlacer.ROUTE, "");
            for (byte[] old : List.of(packet, new byte[]{Eln.packetAwgPlacementMode}, Arrays.copyOf(packet, 5),
                retiredModePacket(wire.parentItemDamage, 7), retiredModePacket(wire.parentItemDamage + 1, 1)))
                ServerPacketHandler.handle(old, player);
            ctx.check("retired mode packets cannot change the item or cancel the active route",
                before.equals(ItemNbt.get(spool)) && RoutePlacer.plan(player.getUUID()) == plan, "");
            CablePlacer.forget(player.getUUID());
            for (var material : UtilityCableMaterial.values()) {
                var selected = wires.stream().filter(w -> w.getMaterial() == material).findFirst().orElseThrow();
                exercisePlacement(ctx, player, selected, material == UtilityCableMaterial.COPPER ? 2 : 6);
            }
            checkInvalidDebit(ctx, player, wire);
        } finally {
            CablePlacer.forget(player.getUUID()); AwgCablePart.forgetLegacyRouting(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
    }

    private static void exercisePlacement(TestContext ctx, net.minecraft.server.level.ServerPlayer player, UtilityCableDescriptor wire, int z) {
        var spool = savedSpool(wire);
        player.setItemInHand(InteractionHand.MAIN_HAND, spool);
        player.setShiftKeyDown(false);
        player.setPos(Vec3.atCenterOf(ctx.at(5, 1, z)));
        click(player, ctx.at(4, 0, z));
        var plan = RoutePlacer.plan(player.getUUID());
        ctx.check("held spool starts the official cable plan with a client-syncable profile",
            plan != null && plan.kind == CablePlacer.ROUTE && RouteSync.stateOf(plan).spec() instanceof CableSpec cable && cable.utility() == wire,
            wire.name);
        click(player, ctx.at(6, 0, z)); click(player, ctx.at(6, 0, z));
        var route = ctx.voxelAt(ctx.at(5, 1, z));
        ctx.check(wire.getMaterial() + " saved spool lays native voxel wire with exact two-meter payment",
            !CablePlacer.active(player.getUUID()) && route != null
                && route.parts.getFirst() instanceof CablePart cable && cable.spec.utility() == wire && cable.paid == 16
                && wire.getRemainingLengthMeters(spool) == 2.125, "remaining=" + wire.getRemainingLengthMeters(spool));
    }

    private static ItemStack savedSpool(UtilityCableDescriptor wire) {
        var spool = wire.newItemStack();
        wire.setRemainingLengthMeters(spool, 4.125);
        var tag = ItemNbt.get(spool);
        tag.putBoolean("utilityLegacyPlacement", true);
        ItemNbt.set(spool, tag);
        return spool;
    }

    private static byte[] retiredModePacket(int wire, int mode) {
        return new byte[]{Eln.packetAwgPlacementMode, (byte) (wire >>> 8), (byte) wire, (byte) mode};
    }

    private static void checkInvalidDebit(TestContext ctx, net.minecraft.server.level.ServerPlayer player, UtilityCableDescriptor wire) {
        var spool = wire.newItemStack();
        var malformed = ItemNbt.get(spool).copy();
        malformed.putString("utilityLengthMeters", "invalid stock");
        ItemNbt.set(spool, malformed);
        player.setItemInHand(InteractionHand.MAIN_HAND, spool);
        player.setPos(Vec3.atCenterOf(ctx.at(5, 1, 8)));
        var start = ctx.at(4, 0, 8);
        var end = ctx.at(6, 0, 8);
        click(player, start);
        click(player, end);
        click(player, end);
        ctx.check("a rejected spool debit rolls back every native cable part without modifying the spool",
            CablePlacer.active(player.getUUID()) && malformed.equals(ItemNbt.get(spool))
                && ctx.level().isEmptyBlock(start.above()) && ctx.level().isEmptyBlock(start.east().above())
                && ctx.level().isEmptyBlock(end.above()), "");
        wire.setRemainingLengthMeters(spool, 4.125);
        click(player, end);
        ctx.check("retrying the same route commits and debits exactly once",
            !CablePlacer.active(player.getUUID()) && wire.getRemainingLengthMeters(spool) == 2.125
                && ctx.voxelAt(start.east().above()) != null, "");
    }

    private static void click(net.minecraft.server.level.ServerPlayer player, net.minecraft.core.BlockPos floor) {
        var hit = new BlockHitResult(Vec3.atLowerCornerOf(floor).add(.5, 1, .5), Direction.UP, floor, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }
    @Override public void measure(TestContext ctx) {}
}
