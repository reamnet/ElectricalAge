package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.network.BuildInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Additive registrations for the fixed reactor. The reactor and panels use native registry identities. */
public final class NuclearReactorContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Eln.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Eln.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Eln.MODID);

    public static final DeferredBlock<NuclearReactorBlock> CONTROLLER =
        BLOCKS.registerBlock("nuclear_reactor", p -> new NuclearReactorBlock(p.dynamicShape(), true), NuclearReactorContent::properties);
    public static final DeferredBlock<NuclearReactorBlock> FRAGMENT =
        BLOCKS.registerBlock("nuclear_reactor_fragment", p -> new NuclearReactorBlock(p.dynamicShape(), false), NuclearReactorContent::properties);
    public static final DeferredItem<NuclearReactorItem> KIT =
        ITEMS.registerItem("nuclear_reactor", NuclearReactorItem::new);
    public static final DeferredItem<Item> SPENT_ASSEMBLY =
        ITEMS.registerSimpleItem("nuclear_spent_assembly");

    public static final DeferredItem<Item> SANDBOX_DEBRIS = ITEMS.registerSimpleItem("nuclear_sandbox_debris");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearReactorController>>
        CONTROLLER_TYPE = ENTITIES.register("nuclear_reactor", () -> new BlockEntityType<>(NuclearReactorController::new, CONTROLLER.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearReactorFragment>>
        FRAGMENT_TYPE = ENTITIES.register("nuclear_reactor_fragment", () -> new BlockEntityType<>(NuclearReactorFragment::new, FRAGMENT.get()));
    public static final DeferredBlock<NuclearPanelBlock> CONTROL_PANEL = BLOCKS.registerBlock(
        "nuclear_control_panel", p -> new NuclearPanelBlock(p.dynamicShape(), true), NuclearReactorContent::properties);
    public static final DeferredBlock<NuclearPanelBlock> ANNUNCIATOR = BLOCKS.registerBlock(
        "nuclear_annunciator", p -> new NuclearPanelBlock(p.dynamicShape(), false), NuclearReactorContent::properties);
    public static final DeferredItem<NuclearPanelItem> CONTROL_PANEL_ITEM =
        ITEMS.registerItem("nuclear_control_panel", p -> new NuclearPanelItem(CONTROL_PANEL.get(), p));
    public static final DeferredItem<NuclearPanelItem> ANNUNCIATOR_ITEM =
        ITEMS.registerItem("nuclear_annunciator", p -> new NuclearPanelItem(ANNUNCIATOR.get(), p));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearPanelEntity>> PANEL_TYPE =
        ENTITIES.register("nuclear_panel", () -> new BlockEntityType<>(NuclearPanelEntity::new, CONTROL_PANEL.get(), ANNUNCIATOR.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<NuclearReactorMenu>> MENU =
        MENUS.register("nuclear_reactor", () -> new MenuType<>(
            (IContainerFactory<NuclearReactorMenu>) NuclearReactorMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private NuclearReactorContent() {}

    private static BlockBehaviour.Properties properties(BlockBehaviour.Properties p) {
        return p.strength(3.5f, 8f).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noLootTable();
    }

    static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(KIT.get());
        output.accept(CONTROL_PANEL_ITEM.get());
        output.accept(ANNUNCIATOR_ITEM.get());
        NuclearBoardContent.addCreativeItems(output);
        output.accept(NuclearFluidModuleBlock.ITEM.get());
    }

    static void register(IEventBus bus) {
        NuclearBoardContent.register(bus);
        NuclearFluidModuleBlock.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(RegisterCapabilitiesEvent.class, event -> {
            // Preserve existing automation at the original controller address.
            event.registerBlockEntity(Capabilities.Item.BLOCK, CONTROLLER_TYPE.get(),
                (controller, side) -> side == null || !(controller.getLevel() instanceof ServerLevel)
                    ? null : controller.inventory().automation(side));
            event.registerBlockEntity(Capabilities.Item.BLOCK, FRAGMENT_TYPE.get(), NuclearReactorFragment::automation);
        });
        bus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar(BuildInfo.channelVersion("1"))
            .playToServer(NuclearReactorControls.Request.TYPE, NuclearReactorControls.Request.CODEC,
                (request, context) -> NuclearReactorControls.handle((ServerPlayer) context.player(), request)));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ServerTickEvent.Pre.class,
            event -> NuclearReactorController.validateConnected());
    }
}
