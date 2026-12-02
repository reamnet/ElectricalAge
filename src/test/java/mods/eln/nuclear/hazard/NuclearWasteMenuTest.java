package mods.eln.nuclear.hazard;

import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.Slot;
import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteMenuTest {
    @Test
    void chamberPrecedesTheThirtySixPlayerSlots() {
        var bin = new NuclearWasteBin(() -> true, () -> fail("No mutation to publish"));
        var chamber = new NuclearWasteSlot(bin, 0, 0);
        var player = new SimpleContainer(36);
        var slots = IntStream.range(0, 36).mapToObj(i -> new Slot(player, i, 0, 0)).toList();
        var menu = new NuclearWasteMenu(null, 0, bin, chamber, slots);
        assertEquals(37, menu.slots.size());
        assertSame(chamber, menu.getSlot(0));
        assertSame(slots.getLast(), menu.getSlot(36));
        assertTrue(menu.quickMoveStack(null, -1).isEmpty());
        assertTrue(menu.quickMoveStack(null, 37).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new NuclearWasteMenu(null, 0, bin, chamber, slots.subList(0, 35)));
    }

    @Test
    void theSpentWidgetSuppliesTheChamberAnchor() {
        var layout = NuclearWasteMenu.layout();
        assertEquals(176, layout.width());
        assertEquals(136, layout.height());
        var spent = layout.get("slot", "spent");
        assertEquals(80, spent.x() + 1);
        assertEquals(23, spent.y() + 1);
        assertEquals(18, spent.w());
    }
}
