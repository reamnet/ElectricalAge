package mods.eln.nuclear;

import mods.eln.Eln;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain expansion items, independent of the legacy descriptor IDs and model generator. */
public final class NuclearContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    private static final Identifier REFERENCE_ITEM_MODEL = Identifier.withDefaultNamespace("clay_ball");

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
        ITEMS.register(modBus);
        modBus.addListener(NuclearContent::materialDefaults);
    }

    private static void materialDefaults(ModifyDefaultComponentsEvent event) {
        for (var holder : ITEMS.getEntries()) {
            if (holder.get() instanceof NuclearMaterialItem material) {
                event.modify(material, (components, context, item) -> {
                    components.set(DataComponents.ITEM_MODEL, REFERENCE_ITEM_MODEL);
                    if (material.isGraded()) {
                        components.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
                    }
                });
            }
        }
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        ITEMS.getEntries().forEach(holder -> output.accept(holder.get()));
    }
}
