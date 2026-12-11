package mods.eln.nuclear;

import mods.eln.nuclear.layout.BoardLayout.Control;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

class NuclearBoardBlock extends Block implements EntityBlock {
    static final IntegerProperty CELL = IntegerProperty.create("cell", 0, NuclearBoardGeometry.CELLS - 1);
    final NuclearBoardContent.Device device;

    NuclearBoardBlock(Properties properties, NuclearBoardContent.Device device) {
        super(properties);
        this.device = device;
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST)
            .setValue(cellProperty(), NuclearBoardGeometry.ORIGIN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, cellProperty());
    }

    IntegerProperty cellProperty() { return CELL; }

    static final class Main extends NuclearBoardBlock {
        private static final IntegerProperty MAIN_CELL = IntegerProperty.create("cell", 0, NuclearBoardGeometry.MAIN_CELLS - 1);

        Main(Properties properties) { super(properties, NuclearBoardContent.Device.MAIN); }

        @Override IntegerProperty cellProperty() { return MAIN_CELL; }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NuclearBoardEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return !level.isClientSide() && type == NuclearBoardContent.ENTITY.get()
            ? (world, pos, block, entity) -> ((NuclearBoardEntity) entity).serverTick() : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown() && hand == InteractionHand.MAIN_HAND && device.main() && control(state, hit) == Control.LOAD_FUEL)
            return useWithoutItem(state, level, pos, player, hit);
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NuclearBoardEntity part)) return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sender)) return InteractionResult.SUCCESS;
        var owner = part.controller(sender.level());
        if (owner == null || !owner.isAvailable(sender.level())) {
            sender.sendOverlayMessage(NuclearPanelEntity.Link.UNAVAILABLE.text());
            return InteractionResult.SUCCESS;
        }
        if (player.isShiftKeyDown() && player.getMainHandItem().isEmpty()) {
            if (owner.canManage(sender, pos)) {
                owner.bind(null);
                sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.cleared"));
            } else sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.manage_denied"));
            return InteractionResult.SUCCESS;
        }
        Control control = control(state, hit);
        if (control == null || control == Control.MENU) NuclearBoardMenu.open(sender, owner, pos);
        else owner.press(sender, pos, control);
        return InteractionResult.SUCCESS;
    }

    static Control control(BlockState state, BlockHitResult hit) {
        var block = (NuclearBoardBlock) state.getBlock();
        var facing = NuclearGeometry.front(state);
        if (block.device.board()) return NuclearBoardGeometry.hit(facing, state.getValue(block.cellProperty()), hit);
        if (block.device != NuclearBoardContent.Device.EMERGENCY || hit.getDirection() != facing.toEnumFacing()) return null;
        var delta = hit.getLocation().subtract(net.minecraft.world.phys.Vec3.atCenterOf(hit.getBlockPos()));
        double side = delta.dot(facing.rotateFromXN(new net.minecraft.world.phys.Vec3(0, 0, 1)));
        return Math.abs(side) <= .23 && Math.abs(delta.y - .13) <= .15 ? Control.AZ5 : null;
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return device.board() && state.getValue(cellProperty()) == NuclearBoardGeometry.ORIGIN;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction fromNeighbor) {
        if (!isSignalSource(state) || fromNeighbor != state.getValue(BlockStateProperties.HORIZONTAL_FACING)
            || !(level.getBlockEntity(pos) instanceof NuclearBoardEntity board)) return 0;
        return board.instruments().auxiliarySignal();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel server
            && NuclearReactorController.loadedEntity(server, pos) instanceof NuclearBoardEntity part) {
            var owner = part.controller(server);
            if (owner != null) owner.dismantle(pos, !player.hasInfiniteMaterials());
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.INVISIBLE; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearBoardGeometry.shape(NuclearGeometry.front(state), state.getValue(cellProperty()), false, device.board());
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return NuclearBoardGeometry.shape(NuclearGeometry.front(state), state.getValue(cellProperty()), true, device.board());
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean data, Player player) {
        return NuclearBoardContent.item(device).toStack();
    }
}
