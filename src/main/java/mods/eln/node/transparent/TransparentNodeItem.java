package mods.eln.node.transparent;

import mods.eln.generic.IDescriptorItem;
import mods.eln.ghost.GhostGroup;
import mods.eln.misc.Coordonate;
import mods.eln.misc.Direction;
import mods.eln.misc.Utils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.function.Supplier;

/**
 * The item of one transparent-node device (1.12: a sub-item of TransparentNodeItem). Places the device's block at the
 * clicked face + the descriptor's spawn delta (rotated by the front), with its ghosts, as in 1.12 placeBlockAt.
 */
public class TransparentNodeItem extends Item implements IDescriptorItem {
    public final TransparentNodeDescriptor descriptor;
    private final Supplier<Block> block;

    public TransparentNodeItem(Properties properties, TransparentNodeDescriptor descriptor, Supplier<Block> block) {
        super(properties);
        this.descriptor = descriptor;
        this.block = block;
    }

    @Override
    public Object getEaDescriptor() {
        return descriptor;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (descriptor instanceof mods.eln.transparentnode.festive.FairyLightsDescriptor) return mods.eln.transparentnode.festive.FairyLightPlacement.INSTANCE.use(this,ctx);
        Level world = ctx.getLevel();
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        Direction direction = Direction.fromIntMinecraftSide(ctx.getClickedFace().get3DDataValue()).getInverse();
        ItemStack held = ctx.getItemInHand();
        Player player = ctx.getPlayer();
        boolean ok = descriptor instanceof mods.eln.utility.modular.BusbarDescriptor bar
            && player != null && ctx.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
            ? bar.placeWithBrush(this, held, player, world, pos, direction)
            : placeAt(held, player, world, pos, direction) != null;
        if (ok && ctx.getPlayer() != null && (!ctx.getPlayer().isCreative() || (mods.eln.generic.ItemNbt.get(ctx.getItemInHand()) != null && mods.eln.generic.ItemNbt.get(ctx.getItemInHand()).contains("carriedAppliance")))) ctx.getItemInHand().shrink(1);
        return ok ? InteractionResult.SUCCESS : InteractionResult.FAIL;
    }

    public net.minecraft.world.level.block.state.BlockState outletPlacedState(Level world, BlockPos pos, Direction front) {
        Block b = block.get();
        return ((TransparentNodeBlock) b).placedState(front, world, pos);
    }

    /** Whether the device may take pos: in the build height and the world border, and the player may build there. */
    static boolean mayBuild(Player player, Level world, BlockPos pos, Direction direction, ItemStack stack) {
        if (world.isOutsideBuildHeight(pos) || !world.getWorldBorder().isWithinBounds(pos)) return false;
        return player == null || world.mayInteract(player, pos) && player.mayUseItemAt(pos, direction.toEnumFacing(), stack);
    }

    private record Placement(Coordonate location, Direction front) {}

    private Placement placement(Player player, Level world, BlockPos pos, Direction direction) {
        Direction front = descriptor.getFrontFromPlace(direction, player);
        int[] delta = {descriptor.getSpawnDeltaX(), descriptor.getSpawnDeltaY(), descriptor.getSpawnDeltaZ()};
        front.rotateFromXN(delta);
        BlockPos at = pos.offset(delta[0], delta[1], delta[2]);
        return new Placement(new Coordonate(at, world), front);
    }

    public record Footprint(java.util.List<BlockPos> cells, String refusal) {}

    /** Preview uses the placed orientation, footprint and existing build checks. */
    public Footprint footprint(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.phys.BlockHitResult hit) {
        if (descriptor instanceof mods.eln.transparentnode.festive.FairyLightsDescriptor
            || descriptor instanceof mods.eln.utility.modular.BusbarDescriptor) return null;
        var world = player.level();
        var clicked = hit.getDirection();
        var side = Direction.fromEnumFacing(clicked).getInverse();
        var planned = placement(player, world, hit.getBlockPos().relative(clicked), side);
        var at = planned.location().pos();
        if (world.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) return null;
        var front = descriptor.mountingFront(world, at, planned.front());
        var ghosts = descriptor.getGhostGroupAt(planned.location(), front);
        if (ghosts == null) return null;
        var cells = new java.util.LinkedHashSet<BlockPos>();
        cells.add(at);
        cells.addAll(ghosts.positions(planned.location()));
        if (cells.size() < 2) return null;
        String refusal = null;
        for (BlockPos part : cells) {
            if (world.getChunkSource().getChunkNow(part.getX() >> 4, part.getZ() >> 4) == null
                || !mayBuild(player, world, part, side, player.getMainHandItem())) {
                refusal = mods.eln.i18n.I18N.tr("Part of the footprint is outside an accessible loaded area.");
                break;
            }
        }
        if (refusal == null && !world.getBlockState(at).canBeReplaced()) refusal = mods.eln.i18n.I18N.tr("The device position is occupied.");
        if (refusal == null) refusal = descriptor.checkCanPlace(planned.location(), front);
        return new Footprint(java.util.List.copyOf(cells), refusal);
    }

    /** 1.12 placeBlockAt; returns the node, or null if it can't be placed. */
    public TransparentNode placeAt(ItemStack stack, Player player, Level world, BlockPos pos, Direction direction) {
        var planned = placement(player, world, pos, direction);
        BlockPos at = planned.location().pos();
        if (!world.getBlockState(at).canBeReplaced()) return null;
        Direction front = descriptor.mountingFront(world, at, planned.front());
        // (where the block can't go, refused before the node exists: past the build height a node was made, holding what
        // the item carried, with no block, and the item was used up)
        if (world.isOutsideBuildHeight(at)) {
            if (player != null) player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("build.tooHigh", world.getMaxY()));
            return null;
        }
        if (!mayBuild(player, world, at, direction, stack)) return null;
        Coordonate coord = planned.location();
        // (and its ghosts' cells: checkCanPlace sees their room and the build height, not the player's rights)
        GhostGroup ghostgroup = descriptor.getGhostGroupAt(coord, front);
        if (ghostgroup != null) for (BlockPos g : ghostgroup.positions(coord)) if (!mayBuild(player, world, g, direction, stack)) return null;

        String error;
        if ((error = descriptor.checkCanPlace(coord, front)) != null) {
            if (player != null) player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(error));
            return null;
        }

        if (ghostgroup != null) ghostgroup.plot(coord, coord, descriptor.getGhostGroupUuid());

        TransparentNode node = new TransparentNode();
        ItemStack placedStack = descriptor instanceof mods.eln.transparentnode.floodlight.FloodlightDescriptor f ? f.placement(stack,direction,player) : stack;
        node.onBlockPlacedBy(coord, front, player, placedStack);
        Block b = block.get();
        if (!world.setBlock(at, b instanceof TransparentNodeBlock tb ? tb.placedState(front, world, at) : b.defaultBlockState(), 3)) {
            // (the block didn't go in after all: the node goes without drops, and the player gets back its item as it would
            // drop now, with what it holds (a tank that joined a box takes its share back out), so nothing is lost or made,
            // with block drops off too)
            ItemStack back = node.element == null ? ItemStack.EMPTY : node.element.getDropItemStack();
            if (ghostgroup != null) ghostgroup.erase(coord);
            node.removeUnplaced();
            if (player == null || !player.isCreative()) {
                stack.shrink(1);
                if (player != null) {
                    if (!back.isEmpty() && !player.getInventory().add(back)) net.minecraft.world.Containers.dropItemStack(world, player.getX(), player.getY(), player.getZ(), back);
                }
                else if (!back.isEmpty()) world.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(world, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, back));
            }
            return null;
        }
        node.checkCanStay(true);
        return node;
    }
}
