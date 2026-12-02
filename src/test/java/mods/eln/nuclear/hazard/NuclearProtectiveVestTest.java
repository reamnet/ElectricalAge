package mods.eln.nuclear.hazard;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.equipment.Equippable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearProtectiveVestTest {
    @Test
    void componentUsesTheChestAndTerraEquipmentAsset() {
        var vest = NuclearProtectiveVest.equippable();
        assertEquals(EquipmentSlot.CHEST, vest.slot());
        assertEquals(Identifier.parse("eln:nuclear_protective_vest"), vest.assetId().orElseThrow().identifier());
        assertNotEquals(Equippable.builder(EquipmentSlot.LEGS).build().slot(), vest.slot());
    }
}
