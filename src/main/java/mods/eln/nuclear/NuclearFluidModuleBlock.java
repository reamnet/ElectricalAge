package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.generic.GenericItemUsingDamageDescriptor;
import mods.eln.sixnode.scada.ScadaLinkerDescriptor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class NuclearFluidModuleBlock extends Block implements EntityBlock {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Eln.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Eln.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Eln.MODID);

    static final String ID = "nuclear_fluid_module";
    public static final String TITLE = "block.eln." + ID;
    public static final net.neoforged.neoforge.registries.DeferredBlock<NuclearFluidModuleBlock> BLOCK =
        BLOCKS.registerBlock(ID, NuclearFluidModuleBlock::new,
            p -> p.strength(3.5f, 8).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noOcclusion().noLootTable());
    public static final net.neoforged.neoforge.registries.DeferredItem<BlockItem> ITEM = ITEMS.registerSimpleBlockItem(BLOCK);
    public static final net.neoforged.neoforge.registries.DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearFluidModule>> ENTITY =
        ENTITIES.register(ID, () -> new BlockEntityType<>(NuclearFluidModule::new, BLOCK.get()));
    public static final net.neoforged.neoforge.registries.DeferredHolder<MenuType<?>, MenuType<NuclearFluidMenu>> MENU =
        MENUS.register(ID, () -> new MenuType<>((IContainerFactory<NuclearFluidMenu>) NuclearFluidMenu::new, FeatureFlags.DEFAULT_FLAGS));

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
    }

    private NuclearFluidModuleBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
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
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case NORTH -> box(1, 0, 2, 15, 16, 15);
            case SOUTH -> box(1, 0, 1, 15, 16, 14);
            case WEST -> box(2, 0, 1, 15, 16, 15);
            default -> box(1, 0, 1, 14, 16, 15);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NuclearFluidModule(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!(level instanceof ServerLevel server) || type != ENTITY.get()) return null;
        return (world, pos, block, entity) -> ((NuclearFluidModule) entity).serverTick(server);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (placer instanceof ServerPlayer player && level.getBlockEntity(pos) instanceof NuclearFluidModule module)
            module.install(player.getUUID());
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                         InteractionHand hand, BlockHitResult hit) {
        if (GenericItemUsingDamageDescriptor.getDescriptor(stack) instanceof ScadaLinkerDescriptor)
            return stack.getItem().useOn(new UseOnContext(player, hand, hit));
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sender && level.getBlockEntity(pos) instanceof NuclearFluidModule module) {
            int physical = switchAt(state, hit);
            if (physical < 0 || player.isShiftKeyDown()) NuclearFluidMenu.open(sender, module);
            else {
                var result = module.command(sender, null, module.physicalCommand(physical));
                sender.sendOverlayMessage(result.text());
                if (result == NuclearCommandFeedback.ACCEPTED) level.playSound(null, pos,
                    mods.eln.sound.ElnSounds.event("eln:nuclear_control_click"), net.minecraft.sounds.SoundSource.BLOCKS, .55f, 1);
            }
        }
        return InteractionResult.SUCCESS;
    }

    static int switchAt(BlockState state, BlockHitResult hit) {
        var front = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (hit.getDirection() != front) return -1;
        var point = hit.getLocation().subtract(hit.getBlockPos().getX(), hit.getBlockPos().getY(), hit.getBlockPos().getZ());
        double across = switch (front) {
            case NORTH -> 1 - point.x;
            case SOUTH -> point.x;
            case WEST -> point.z;
            default -> 1 - point.z;
        };
        int channel = across >= .15 && across <= .44 ? 0 : across >= .56 && across <= .85 ? 1 : -1;
        if (channel < 0) return -1;
        if (point.y >= .19 && point.y <= .43) return channel;
        if (point.y < .485 || point.y > .58) return -1;
        return 2 + 2 * channel + (across >= (channel == 0 ? .29 : .70) ? 1 : 0);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) { return List.of(ITEM.toStack()); }
}
