package mods.eln.nuclear.hazard;

import mods.eln.Eln;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NuclearWasteLockerContent {
    private static final String ID = "nuclear_waste_locker";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Eln.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Eln.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Eln.MODID);

    public static final DeferredBlock<NuclearWasteLockerBlock> BLOCK =
        BLOCKS.registerBlock(ID, NuclearWasteLockerBlock::new,
            p -> p.strength(3.5f, 8f).sound(SoundType.METAL).pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredItem<BlockItem> ITEM =
        ITEMS.registerSimpleBlockItem(BLOCK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearWasteLockerEntity>>
        ENTITY = ENTITIES.register(ID, () -> new BlockEntityType<>(NuclearWasteLockerEntity::new, BLOCK.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<NuclearWasteMenu>>
        MENU = MENUS.register(ID, () -> new MenuType<>(NuclearWasteMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private NuclearWasteLockerContent() {}

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener(RegisterCapabilitiesEvent.class, event -> event.registerBlockEntity(
            Capabilities.Item.BLOCK, ENTITY.get(),
            (entity, side) -> side != null && entity.bin().available() ? entity.automation(side) : null));
    }
}
