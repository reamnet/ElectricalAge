package mods.eln.nuclear.hazard;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteTransactionTest {
    @Test
    void zeroAndEmptyRollbackLeaveTheBinUntouched() {
        var bin = new NuclearWasteBin(() -> true, () -> fail("No mutation to publish"));
        var handler = new WorldlyContainerWrapper(bin, Direction.UP);
        try (var tx = Transaction.openRoot()) {
            assertEquals(0, handler.insert(0, ItemResource.EMPTY, 0, tx));
            assertThrows(IndexOutOfBoundsException.class, () -> handler.extract(1, ItemResource.EMPTY, 0, tx));
        }
        assertTrue(bin.contents().stack().isEmpty());
        assertFalse(bin.transferring());
    }
}
