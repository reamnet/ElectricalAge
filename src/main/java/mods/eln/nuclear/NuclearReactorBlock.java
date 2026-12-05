package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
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

public final class NuclearReactorBlock extends Block implements EntityBlock {
    private final boolean controller;

    NuclearReactorBlock(Properties properties, boolean controller) {
        super(properties);
        this.controller = controller;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return controller ? new NuclearReactorController(pos, state) : new NuclearReactorFragment(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        if (type == NuclearReactorContent.CONTROLLER_TYPE.get()) {
            return (world, pos, block, entity) -> ((NuclearReactorController) entity).serverTick();
        }
        if (type == NuclearReactorContent.FRAGMENT_TYPE.get()) {
            return (world, pos, block, entity) -> ((NuclearReactorFragment) entity).serverTick();
        }
        return null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (mods.eln.generic.GenericItemUsingDamageDescriptor.getDescriptor(stack) instanceof mods.eln.sixnode.scada.ScadaLinkerDescriptor)
            return stack.getItem().useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, hit));
        if (controller || !stack.is(Items.WATER_BUCKET)) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel server) || !server.mayInteract(player, pos)) return InteractionResult.PASS;
        if (!(NuclearReactorController.loadedEntity(server, pos) instanceof NuclearReactorFragment part)) {
            return InteractionResult.PASS;
        }
        var owner = NuclearReactorController.resolve(server, part.binding());
        if (owner == null || !owner.fillWaterBucket(pos, hit.getDirection())) return InteractionResult.PASS;
        if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        var entity = level.getBlockEntity(pos);
        if (controller && entity instanceof NuclearReactorController reactor) {
            if (player instanceof ServerPlayer sender && reactor.binding() != null)
                NuclearReactorMenu.open(sender, pos, reactor.binding(), NuclearReactorControls.LOCAL);
        } else if (entity instanceof NuclearReactorFragment fragment) {
            var owner = fragment.loadedOwner();
            if (owner == null) return InteractionResult.PASS;
            int slot = owner.footprint().itemSlot(pos, hit.getDirection());
            if (slot < 0) return InteractionResult.PASS;
            if (player instanceof ServerPlayer sender
                && NuclearReactorMenu.open(sender, owner.getBlockPos(), owner.binding(), NuclearReactorControls.LOCAL).isPresent()) {
                owner.operateHatch(slot);
            }
        } else return InteractionResult.PASS;
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearGeometry.housing(NuclearGeometry.front(state), offset(level, pos), false);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearGeometry.housing(NuclearGeometry.front(state), offset(level, pos), true);
    }

    private BlockPos offset(BlockGetter level, BlockPos pos) {
        if (controller) return BlockPos.ZERO;
        return level.getBlockEntity(pos) instanceof NuclearReactorFragment part ? part.cellOffset() : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (params.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
            instanceof NuclearReactorController reactor && reactor.sandboxDamage()) return List.of();
        return controller ? List.of(NuclearReactorContent.KIT.toStack()) : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        return NuclearReactorContent.KIT.toStack();
    }
}
