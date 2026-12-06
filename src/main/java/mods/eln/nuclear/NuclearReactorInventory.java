package mods.eln.nuclear;

import net.minecraft.core.Direction;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.BooleanSupplier;

/** The controller's two slots, shared by its menu and sided item capability. */
public final class NuclearReactorInventory extends SimpleContainer implements WorldlyContainer {
    public static final int FUEL = 0;
    public static final int SPENT = 1;

    private final NuclearReactorController owner;
    private boolean depositingSpent;

    NuclearReactorInventory(NuclearReactorController owner) {
        super(2);
        this.owner = owner;
    }

    public static int fuelGrade(ItemStack stack) {
        return stack.is(NuclearContent.FUEL_ASSEMBLY.get()) ? NuclearGrade.read(stack).orElse(0) : 0;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SPENT) return depositingSpent && ItemStack.isSameItemSameComponents(stack, NuclearReactorContent.SPENT_ASSEMBLY.toStack());
        return slot == FUEL && owner.fuelLoading() && fuelGrade(stack) > 0;
    }

    @Override
    public int[] getSlotsForFace(Direction side) { return new int[]{FUEL, SPENT}; }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == FUEL && owner.canAutomate() && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return owner.canAutomate() && owner.wasteExtraction() && slot == SPENT && stack.is(NuclearReactorContent.SPENT_ASSEMBLY.get());
    }

    @Override
    public void setChanged() {
        super.setChanged();
        owner.setChanged();
    }

    WorldlyContainerWrapper automation(Direction side) {
        return automation(side, () -> true);
    }

    WorldlyContainerWrapper automation(Direction side, BooleanSupplier validAttachment) {
        return new WorldlyContainerWrapper(this, side) {
            private boolean current() {
                return owner.canAutomate() && validAttachment.getAsBoolean();
            }

            @Override
            public ItemResource getResource(int slot) {
                return current() ? super.getResource(slot) : ItemResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int slot) {
                return current() ? super.getAmountAsLong(slot) : 0;
            }

            @Override
            public long getCapacityAsLong(int slot, ItemResource resource) {
                return current() ? super.getCapacityAsLong(slot, resource) : 0;
            }

            @Override
            public boolean isValid(int slot, ItemResource resource) {
                return current() && super.isValid(slot, resource);
            }

            @Override
            public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) {
                return current() ? super.insert(slot, resource, amount, transaction) : 0;
            }

            @Override
            public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
                return current() ? super.extract(slot, resource, amount, transaction) : 0;
            }
        };
    }

    boolean hasSpentRoom() {
        return hasSpentRoom(1);
    }

    int spentCapacity() { return getMaxStackSize(NuclearReactorContent.SPENT_ASSEMBLY.toStack()); }

    boolean hasSpentRoom(int count) {
        ItemStack output = getItem(SPENT);
        return (output.isEmpty() || ItemStack.isSameItemSameComponents(output, NuclearReactorContent.SPENT_ASSEMBLY.toStack()))
            && output.getCount() <= spentCapacity() - count;
    }

    /** Shares slot journals with the sided capability. The work change occurs before commit notifications. */
    boolean exchange(boolean deposit, boolean load, Runnable commitWork) {
        if (Transaction.getLifecycle() != Transaction.Lifecycle.NONE) return false;
        if (!deposit && !load) {
            commitWork.run();
            return true;
        }
        var slots = VanillaContainerWrapper.of(this);
        try (var transaction = Transaction.openRoot()) {
            if (deposit) {
                depositingSpent = true;
                try {
                    if (slots.insert(SPENT, ItemResource.of(NuclearReactorContent.SPENT_ASSEMBLY.toStack()),
                        1, transaction) != 1) return false;
                } finally {
                    depositingSpent = false;
                }
            }
            if (load && slots.extract(FUEL, ItemResource.of(getItem(FUEL)), 1, transaction) != 1) return false;
            commitWork.run();
            transaction.commit();
            return true;
        }
    }
}
