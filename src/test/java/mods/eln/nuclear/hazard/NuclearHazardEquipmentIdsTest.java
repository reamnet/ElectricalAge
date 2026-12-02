package mods.eln.nuclear.hazard;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearHazardEquipmentIdsTest {
    @Test
    void declaredEquipmentKeysAreStableWithoutDereferencingRegistrations() {
        assertEquals(Identifier.parse("eln:nuclear_dosimeter"), NuclearHazardEquipment.DOSIMETER.getId());
        assertEquals(Identifier.parse("eln:nuclear_protective_vest"), NuclearHazardEquipment.VEST.getId());
        assertNotEquals(NuclearWasteLockerContent.ITEM.getId(), NuclearHazardEquipment.VEST.getId());
    }
}
