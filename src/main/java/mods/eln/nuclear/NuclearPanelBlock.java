package mods.eln.nuclear;

import mods.eln.nuclear.NuclearReactorControls.Action;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public final class NuclearPanelBlock extends Block implements EntityBlock {
    private final boolean console;

    NuclearPanelBlock(Properties properties, boolean console) {
        super(properties);
        this.console = console;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, net.minecraft.core.Direction.WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NuclearPanelEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == NuclearReactorContent.PANEL_TYPE.get()
            ? (world, pos, block, entity) -> ((NuclearPanelEntity) entity).serverTick() : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (level instanceof ServerLevel server
            && NuclearReactorController.loadedEntity(server, pos) instanceof NuclearPanelEntity panel) {
            if (placer != null) panel.installedBy(placer.getUUID());
            var target = NuclearPanelItem.target(stack);
            panel.bind(target);
            if (target != null && placer instanceof ServerPlayer sender) sender.sendOverlayMessage(panel.feedback(sender));
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NuclearPanelEntity panel)) return InteractionResult.PASS;
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (player instanceof ServerPlayer sender) {
                if (!panel.canManage(sender)) sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.manage_denied"));
                else {
                    panel.bind(null);
                    sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.cleared"));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!console) {
            if (player instanceof ServerPlayer sender) sender.sendOverlayMessage(panel.feedback(sender));
            return InteractionResult.SUCCESS;
        }
        Action action = NuclearGeometry.button(state, hit);
        if (level.isClientSide() && action != null) panel.press(action);
        if (player instanceof ServerPlayer sender) {
            if (action == null) NuclearReactorMenu.openPanel(sender, panel);
            else if (!NuclearReactorControls.press(sender, panel, action)) {
                var feedback = panel.link() == NuclearPanelEntity.Link.LINKED
                    ? Component.translatable("eln.nuclear.link.action_denied") : panel.feedback(sender);
                sender.sendOverlayMessage(feedback);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearGeometry.panel(console).shape(NuclearGeometry.front(state));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearGeometry.panel(console).collision(NuclearGeometry.front(state));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of((console ? NuclearReactorContent.CONTROL_PANEL_ITEM : NuclearReactorContent.ANNUNCIATOR_ITEM).toStack());
    }
}
