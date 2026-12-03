package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.misc.Coordonate;
import mods.eln.misc.Direction;
import mods.eln.node.NodeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.BlockSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Places one kit through the normal item-use multiblock snapshot and permission path. */
public final class NuclearReactorItem extends Item {
    NuclearReactorItem(Properties properties) { super(properties); }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("eln.nuclear.kit.foundation"));
        tooltip.accept(Component.translatable("eln.nuclear.kit.fluid"));
        tooltip.accept(Component.translatable("eln.nuclear.kit.fuel"));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;
        if (context.getLevel().isClientSide()) return InteractionResult.SUCCESS;
        ServerLevel level = (ServerLevel) context.getLevel();
        BlockPos origin = context.getClickedPos().relative(context.getClickedFace());
        var facing = player.getDirection().getOpposite();
        var front = Direction.fromIntMinecraftSide(facing.get3DDataValue());
        var footprint = new NuclearReactorFootprint(origin, front);
        var binding = new NuclearReactorBinding(level.dimension().identifier(), origin, UUID.randomUUID());
        if (!canPlace(level, player, context, footprint)) return InteractionResult.FAIL;

        BlockState fragment = NuclearReactorContent.FRAGMENT.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        BlockState controller = NuclearReactorContent.CONTROLLER.get().defaultBlockState()
            .setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        List<BlockSnapshot> changes = new ArrayList<>(27);
        boolean formed = false;
        try {
            for (BlockPos pos : footprint.cells()) {
                if (pos.equals(origin)) continue;
                if (!place(level, pos, fragment, changes)
                    || !(NuclearReactorController.loadedEntity(level, pos) instanceof NuclearReactorFragment part)) {
                    return InteractionResult.FAIL;
                }
                part.bind(binding);
            }
            if (!place(level, origin, controller, changes)
                || !(NuclearReactorController.loadedEntity(level, origin) instanceof NuclearReactorController owner)) {
                return InteractionResult.FAIL;
            }
            owner.form(binding, player.getUUID());
            formed = true;
            if (!player.hasInfiniteMaterials()) context.getItemInHand().shrink(1);
            return InteractionResult.SUCCESS;
        } finally {
            if (!formed) {
                for (BlockSnapshot change : changes.reversed()) {
                    change.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                }
            }
        }
    }

    private static boolean place(ServerLevel level, BlockPos pos, BlockState state, List<BlockSnapshot> changes) {
        var snapshot = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return false;
        changes.add(snapshot);
        return true;
    }

    private static boolean canPlace(ServerLevel level, Player player, UseOnContext context, NuclearReactorFootprint footprint) {
        for (BlockPos pos : footprint.cells()) {
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
            var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(pos).isAir() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return false;
            var coordinate = new Coordonate(pos, level);
            if ((Eln.ghostManager != null && Eln.ghostManager.getGhost(coordinate) != null)
                || (NodeManager.instance != null && (NodeManager.instance.getNodeFromCoordonate(coordinate) != null
                    || NodeManager.instance.hasOrphanAt(coordinate)))) return false;
            if (!level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()))) return false;
            if (pos.getY() == footprint.origin().getY()) {
                BlockPos support = pos.below();
                if (!level.isInWorldBounds(support)
                    || !chunk.getBlockState(support).isFaceSturdy(level, support, net.minecraft.core.Direction.UP)) return false;
            }
        }
        return true;
    }
}
