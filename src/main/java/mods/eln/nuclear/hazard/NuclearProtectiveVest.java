package mods.eln.nuclear.hazard;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;

import java.util.List;

public final class NuclearProtectiveVest {
    private static final ResourceKey<EquipmentAsset> ASSET = ResourceKey.create(EquipmentAssets.ROOT_ID,
        Identifier.fromNamespaceAndPath("eln", "nuclear_protective_vest"));

    private NuclearProtectiveVest() {}

    public static Equippable equippable() {
        return Equippable.builder(EquipmentSlot.CHEST).setAsset(ASSET).build();
    }

    public static Item.Properties properties() {
        return new Item.Properties().stacksTo(1).component(DataComponents.EQUIPPABLE, equippable())
            .component(DataComponents.LORE, new ItemLore(List.of(Component.translatable("item.eln.nuclear_protective_vest.desc"))));
    }
}
