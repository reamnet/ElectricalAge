package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.misc.Coordonate;
import mods.eln.misc.Direction;
import mods.eln.node.NodeManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.common.util.BlockSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

final class NuclearBoardItem extends Item {
    final NuclearBoardContent.Device device;

    NuclearBoardItem(Properties properties, NuclearBoardContent.Device device) {
        super(properties.useBlockDescriptionPrefix());
        this.device = device;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        if (player == null) return InteractionResult.FAIL;
        if (!(context.getLevel() instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sender)) return InteractionResult.FAIL;
        BlockPos touched = context.getClickedPos();
        var clicked = NuclearReactorController.loadedEntity(server, touched);
        var stack = context.getItemInHand();
        if (player.isShiftKeyDown() && (clicked instanceof NuclearReactorController || clicked instanceof NuclearReactorFragment)) {
            var reactor = clicked instanceof NuclearReactorController controller ? controller
                : ((NuclearReactorFragment) clicked).loadedOwner();
            if (reactor != null && server.mayInteract(player, touched) && reactor.authorized(sender) && reactor.binding() != null) {
                NuclearPanelItem.bind(stack, reactor.binding());
                sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.saved", NuclearPanelItem.address(reactor.binding())));
            } else sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.denied"));
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && clicked instanceof NuclearBoardEntity part) {
            var owner = part.controller(server);
            var target = NuclearPanelItem.target(stack);
            var reactor = owner == null ? null : NuclearReactorControls.linked(server, owner.getBlockPos(), target);
            if (owner != null && owner.canManage(sender, touched) && reactor != null && reactor.authorized(sender)) {
                owner.bind(target);
                sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.relinked", NuclearPanelItem.address(target)));
            } else sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.target_inaccessible"));
            return InteractionResult.SUCCESS;
        }

        var root = touched.relative(context.getClickedFace());
        var facing = player.getDirection().getOpposite();
        var front = Direction.fromIntMinecraftSide(facing.get3DDataValue());
        var block = NuclearBoardContent.block(device).get();
        var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
        var cells = cells(device);
        for (int cell : cells) {
            var pos = NuclearBoardGeometry.at(root, front, cell);
            if (!canPlace(server, player, context, pos, NuclearBoardGeometry.floor(cell))) {
                sender.sendOverlayMessage(Component.translatable("eln.nuclear.board.obstructed"));
                return InteractionResult.FAIL;
            }
        }
        var identity = UUID.randomUUID();
        var changes = new ArrayList<BlockSnapshot>(cells.size());
        boolean committed = false;
        try {
            for (int cell : cells) {
                var pos = NuclearBoardGeometry.at(root, front, cell);
                if (!place(server, pos, state.setValue(block.cellProperty(), cell), changes)
                    || !(NuclearReactorController.loadedEntity(server, pos) instanceof NuclearBoardEntity part)) return InteractionResult.FAIL;
                part.install(identity, player.getUUID());
            }
            var controller = (NuclearBoardEntity) NuclearReactorController.loadedEntity(server, root);
            var target = NuclearPanelItem.target(stack);
            var reactor = NuclearReactorControls.linked(server, root, target);
            if (target != null) {
                if (reactor == null || reactor.authorized(sender)) {
                    controller.bind(target);
                    sender.sendOverlayMessage(controller.feedback());
                } else sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.denied"));
            }
            committed = true;
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            return InteractionResult.SUCCESS;
        } finally {
            if (!committed) {
                for (var change : changes.reversed()) {
                    change.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
                }
            }
        }
    }

    static List<Integer> cells(NuclearBoardContent.Device device) {
        return switch (device) {
            case MAIN -> List.of(0, 2, 3, 4, 5, 6, 7, 8, 9, NuclearBoardGeometry.ORIGIN);
            case BOARD -> List.of(0, 2, 3, 4, 5, NuclearBoardGeometry.ORIGIN);
            default -> List.of(NuclearBoardGeometry.ORIGIN);
        };
    }

    private static boolean place(ServerLevel level, BlockPos pos, BlockState state, List<BlockSnapshot> changes) {
        var snap = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return false;
        changes.add(snap);
        return true;
    }

    private static boolean canPlace(ServerLevel level, Player player, UseOnContext context, BlockPos pos, boolean support) {
        if (!NuclearReactorController.isLoaded(level, pos) || !level.getWorldBorder().isWithinBounds(pos)
            || !level.getBlockState(pos).isAir() || !level.mayInteract(player, pos)
            || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())
            || !level.isUnobstructed(null, Shapes.block().move(pos.getX(), pos.getY(), pos.getZ()))) return false;
        var coordinate = new Coordonate(pos, level);
        if ((Eln.ghostManager != null && Eln.ghostManager.getGhost(coordinate) != null)
            || (NodeManager.instance != null && (NodeManager.instance.getNodeFromCoordonate(coordinate) != null
                || NodeManager.instance.hasOrphanAt(coordinate)))) return false;
        return !support || supported(level, pos);
    }

    static boolean supported(Level level, BlockPos pos) {
        var below = pos.below();
        return level.isInWorldBounds(below)
            && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || NuclearPanelItem.target(stack) == null
            || player.pick(player.blockInteractionRange(), 0, false).getType() != HitResult.Type.MISS) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(NuclearPanelItem.TARGET));
            player.sendOverlayMessage(Component.translatable("eln.nuclear.link.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        var target = NuclearPanelItem.target(stack);
        tooltip.accept(target == null ? NuclearPanelEntity.Link.UNLINKED.text()
            : Component.translatable("eln.nuclear.link.item_target", NuclearPanelItem.address(target)));
        if (device.board()) tooltip.accept(Component.translatable(device.main() ? "eln.nuclear.main.foundation" : "eln.nuclear.board.foundation"));
        tooltip.accept(Component.translatable("eln.nuclear.board.bind_tip"));
        tooltip.accept(Component.translatable("eln.nuclear.board.relink_tip"));
        tooltip.accept(Component.translatable("eln.nuclear.link.item_clear_tip"));
    }
}
