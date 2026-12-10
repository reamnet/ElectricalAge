package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.network.BuildInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.network.IContainerFactory;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;

public final class NuclearBoardContent {
    public enum Device {
        BOARD("nuclear_advanced_board"), RODS("nuclear_rod_panel"), ALARMS("nuclear_alarm_panel"),
        POWER("nuclear_power_meter"), EMERGENCY("nuclear_emergency_station"), MONITOR("nuclear_monitor"),
        MAIN("nuclear_main_console");

        public final String id;

        Device(String id) { this.id = id; }
        public boolean board() { return this == BOARD || main(); }
        public boolean main() { return this == MAIN; }
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Eln.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Eln.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Eln.MODID);
    private static final EnumMap<Device, DeferredBlock<NuclearBoardBlock>> DEVICES = new EnumMap<>(Device.class);
    private static final EnumMap<Device, DeferredItem<NuclearBoardItem>> KITS = new EnumMap<>(Device.class);

    static {
        for (var device : Device.values()) {
            DEVICES.put(device, BLOCKS.registerBlock(device.id, p -> device.main() ? new NuclearBoardBlock.Main(p) : new NuclearBoardBlock(p, device),
                p -> p.strength(3.5f, 8).dynamicShape().sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE).noLootTable()));
            KITS.put(device, ITEMS.registerItem(device.id, p -> new NuclearBoardItem(p, device)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearBoardEntity>> ENTITY =
        ENTITIES.register("nuclear_operator_station", () -> new BlockEntityType<>(NuclearBoardEntity::new,
            DEVICES.values().stream().map(DeferredBlock::get).toArray(net.minecraft.world.level.block.Block[]::new)));
    public static final DeferredHolder<MenuType<?>, MenuType<NuclearBoardMenu>> MENU =
        MENUS.register("nuclear_operator_station", () -> new MenuType<>(
            (IContainerFactory<NuclearBoardMenu>) NuclearBoardMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private NuclearBoardContent() { }

    static DeferredBlock<NuclearBoardBlock> block(Device device) { return DEVICES.get(device); }
    static DeferredItem<NuclearBoardItem> item(Device device) { return KITS.get(device); }

    static void addCreativeItems(CreativeModeTab.Output output) {
        for (var item : KITS.values()) output.accept(item.get());
    }

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar(BuildInfo.channelVersion("1"))
            .playToServer(NuclearBoardMenu.Request.TYPE, NuclearBoardMenu.Request.CODEC,
                (request, context) -> NuclearBoardMenu.handle((ServerPlayer) context.player(), request)));
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, event -> {
            if (event.getPlayer() instanceof ServerPlayer player && event.getState().getBlock() instanceof NuclearBoardBlock
                && NuclearReactorController.loadedEntity(player.level(), event.getPos()) instanceof NuclearBoardEntity part
                && part.awaitingController(player.level())) {
                event.setCanceled(true);
                player.sendOverlayMessage(NuclearPanelEntity.Link.UNAVAILABLE.text());
            }
        });
    }
}
