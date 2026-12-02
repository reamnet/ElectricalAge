package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.nuclear.hazard.NuclearHazardEquipment;
import mods.eln.nuclear.hazard.NuclearWasteLockerContent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain expansion items, independent of the legacy descriptor IDs and model generator. */
public final class NuclearContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Eln.MODID);
    public static final net.neoforged.neoforge.registries.DeferredBlock<Block> ORE = BLOCKS.registerBlock(
        "nuclear_ore", Block::new, p -> p.mapColor(MapColor.STONE).strength(3.0f, 5.0f)
            .requiresCorrectToolForDrops().sound(SoundType.STONE));
    public static final net.neoforged.neoforge.registries.DeferredBlock<Block> DEEPSLATE_ORE = BLOCKS.registerBlock(
        "deepslate_nuclear_ore", Block::new, p -> p.mapColor(MapColor.DEEPSLATE).strength(4.5f, 5.0f)
            .requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE));
    public static final DeferredItem<BlockItem> ORE_ITEM = ITEMS.registerItem("nuclear_ore", p -> new BlockItem(ORE.get(), p));
    public static final DeferredItem<BlockItem> DEEPSLATE_ORE_ITEM = ITEMS.registerItem("deepslate_nuclear_ore", p -> new BlockItem(DEEPSLATE_ORE.get(), p));
    public static final DeferredItem<NuclearMaterialItem> RAW_ORE = registerMaterial("nuclear_raw_ore", false);

    public static final DeferredItem<NuclearMaterialItem> CONCENTRATE = registerMaterial("nuclear_concentrate", true);
    public static final DeferredItem<NuclearMaterialItem> ROD_BLANK = registerMaterial("nuclear_rod_blank", false);
    public static final DeferredItem<NuclearMaterialItem> FUEL_ROD = registerMaterial("nuclear_fuel_rod", true);
    public static final DeferredItem<NuclearMaterialItem> FUEL_ASSEMBLY = registerMaterial("nuclear_fuel_assembly", true);

    private NuclearContent() {
    }

    private static DeferredItem<NuclearMaterialItem> registerMaterial(String path, boolean graded) {
        return ITEMS.registerItem(path, properties -> new NuclearMaterialItem(properties, graded));
    }

    public static void register(IEventBus modBus) {
        NuclearGrade.register(modBus);
        NuclearReactorContent.register(modBus);
        NuclearHazardEquipment.register(modBus);
        NuclearWasteLockerContent.register(modBus);
        mods.eln.nuclear.hazard.NuclearHazards.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(NuclearContent::materialDefaults);
    }

    private static void materialDefaults(ModifyDefaultComponentsEvent event) {
        for (var holder : ITEMS.getEntries()) {
            if (holder.get() instanceof NuclearMaterialItem material) {
                event.modify(material, (components, context, item) -> {
                    if (material.isGraded()) {
                        components.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
                    }
                });
            }
        }
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        ITEMS.getEntries().forEach(holder -> output.accept(holder.get()));
        NuclearReactorContent.addCreativeItems(output);
        output.accept(NuclearHazardEquipment.DOSIMETER.get());
        output.accept(NuclearHazardEquipment.VEST.get());
        output.accept(NuclearWasteLockerContent.ITEM.get());
    }
}
