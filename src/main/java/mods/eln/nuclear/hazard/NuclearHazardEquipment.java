package mods.eln.nuclear.hazard;

import mods.eln.Eln;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NuclearHazardEquipment {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Eln.MODID);
    public static final DeferredItem<NuclearDosimeterItem> DOSIMETER =
        ITEMS.registerItem("nuclear_dosimeter", NuclearDosimeterItem::new);
    public static final DeferredItem<Item> VEST =
        ITEMS.registerSimpleItem("nuclear_protective_vest", NuclearProtectiveVest::properties);

    private NuclearHazardEquipment() {}

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }
}
