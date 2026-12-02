package mods.eln.nuclear.hazard;

import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteSlotTest {
    @Test
    void chamberUsesItsSuppliedAnchorAndGuardsStalePickup() {
        var bin = new NuclearWasteBin(() -> false, () -> fail("Pure queries cannot dirty the bin"));
        var slot = new NuclearWasteSlot(bin, 80, 23);
        assertEquals(0, slot.getSlotIndex());
        assertEquals(80, slot.x);
        assertEquals(23, slot.y);
        assertFalse(slot.mayPlace(ItemStack.EMPTY));
        assertFalse(slot.mayPickup(null));
    }
}
