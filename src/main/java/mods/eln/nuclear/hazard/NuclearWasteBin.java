package mods.eln.nuclear.hazard;

import net.minecraft.core.Direction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.BooleanSupplier;

/** The same chamber backs native menu slots and the sided transaction adapter. */
public final class NuclearWasteBin extends SimpleContainer implements WorldlyContainer {
    public static final int CHAMBER = 0;

    private final BooleanSupplier available;
    private final Runnable dirty;
    private final RootCommitJournal transfer = new RootCommitJournal(() -> {});
    private NuclearWasteContents committed = NuclearWasteContents.EMPTY;

    public NuclearWasteBin(BooleanSupplier available, Runnable dirty) {
        super(1);
        this.available = available;
        this.dirty = dirty;
    }

    public boolean available() {
        return available.getAsBoolean();
    }

    public boolean transferring() {
        return transfer.isInTransaction();
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{CHAMBER};
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot != CHAMBER || !available() || !NuclearWasteInputs.accepts(stack)) return false;
        var current = getItem(CHAMBER);
        return current.isEmpty() || ItemStack.isSameItemSameComponents(current, stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == CHAMBER && available() && NuclearWasteInputs.accepts(stack);
    }

    @Override
    public void onTransfer(int slot, int delta, TransactionContext transaction) {
        transfer.updateSnapshots(transaction);
    }

    @Override
    public void setChanged() {
        super.setChanged();
        var stack = getItem(CHAMBER);
        if (!ItemStack.matches(committed.stack(), stack)) {
            committed = new NuclearWasteContents(stack);
            dirty.run();
        }
    }

    public NuclearWasteContents contents() {
        return transferring() ? committed : new NuclearWasteContents(getItem(CHAMBER));
    }

    /** Installs decoded data without issuing a gameplay dirty notification. */
    public void restore(NuclearWasteContents data) {
        super.setItem(CHAMBER, data.stack(), true);
        committed = data;
    }

    ItemStack takeForRelease() {
        var stack = contents().stack();
        restore(NuclearWasteContents.EMPTY);
        return stack;
    }
}
