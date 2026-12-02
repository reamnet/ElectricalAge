package mods.eln.nuclear.hazard;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteBinTest {
    @Test
    void allSidesAddressTheSameSingleChamber() {
        var bin = new NuclearWasteBin(() -> true, () -> fail("Pure queries cannot dirty the bin"));
        assertEquals(1, bin.getContainerSize());
        assertTrue(bin.contents().stack().isEmpty());
        for (var side : Direction.values()) assertArrayEquals(new int[]{0}, bin.getSlotsForFace(side));
        assertFalse(bin.canPlaceItem(1, ItemStack.EMPTY));
        assertFalse(bin.canTakeItemThroughFace(-1, ItemStack.EMPTY, Direction.NORTH));
    }

    @Test
    void unavailableBinRefusesBothSidedOperations() {
        var bin = new NuclearWasteBin(() -> false, () -> fail("Pure queries cannot dirty the bin"));
        assertFalse(bin.available());
        assertFalse(bin.canPlaceItemThroughFace(0, ItemStack.EMPTY, Direction.UP));
        assertFalse(bin.canTakeItemThroughFace(0, ItemStack.EMPTY, Direction.UP));
    }
}
