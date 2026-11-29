package mods.eln.nuclear;

import java.util.function.DoubleUnaryOperator;
import mods.eln.misc.Utils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** One server-owned operation, paid in delivered EA joules and bound to its input components. */
public final class CentrifugeWork {
    public static final double COST_JOULES = 80_000;
    private ItemStack bound = ItemStack.EMPTY;
    private double paid;

    public double paidJoules() { return paid; }

    /** Runs once on the server thread after the native machine has booked the electrical step. */
    public void tick(Container inventory, int inputSlot, int outputSlot, boolean enabled,
                     double maxRequest, DoubleUnaryOperator takeJoules) {
        if (inputSlot == outputSlot) throw new IllegalArgumentException("input and output slots must differ");
        ItemStack input = inventory.getItem(inputSlot);
        if (!sameInput(input, bound)) {
            bound = ItemStack.EMPTY;
            paid = 0;
        }
        ItemStack product = NuclearProcessing.upgraded(input);
        if (product.isEmpty()) {
            bound = ItemStack.EMPTY;
            paid = 0;
            return;
        }
        if (!enabled || !hasSpace(inventory, outputSlot, product)) return;
        if (bound.isEmpty()) bound = input.copyWithCount(1);
        if (paid < COST_JOULES) {
            if (!Double.isFinite(maxRequest) || maxRequest <= 0) return;
            double requested = Math.min(maxRequest, COST_JOULES - paid);
            double delivered = takeJoules.applyAsDouble(requested);
            if (!Double.isFinite(delivered) || delivered <= 0 || delivered > requested) return;
            paid = Math.min(COST_JOULES, paid + delivered);
        }
        if (paid < COST_JOULES) return;
        // Recheck after the payment callback before touching either inventory slot.
        input = inventory.getItem(inputSlot);
        product = NuclearProcessing.upgraded(input);
        if (!sameInput(input, bound) || !hasSpace(inventory, outputSlot, product)) {
            if (!sameInput(input, bound)) { bound = ItemStack.EMPTY; paid = 0; }
            return;
        }
        ItemStack output = inventory.getItem(outputSlot);
        ItemStack next = output.isEmpty() ? product : output.copyWithCount(output.getCount() + 1);
        inventory.removeItem(inputSlot, 1);
        inventory.setItem(outputSlot, next);
        bound = ItemStack.EMPTY;
        paid = 0;
        inventory.setChanged();
    }

    private static boolean hasSpace(Container inventory, int slot, ItemStack product) {
        ItemStack output = inventory.getItem(slot);
        return NuclearProcessing.acceptsOutput(output, product) && output.getCount() < inventory.getMaxStackSize();
    }

    private static boolean sameInput(ItemStack a, ItemStack b) {
        return !a.isEmpty() && !b.isEmpty() && ItemStack.isSameItemSameComponents(a, b);
    }

    public void write(CompoundTag tag) {
        tag.remove("input");
        tag.remove("paid");
        var item = Utils.saveItem(bound);
        if (item != null && paid > 0 && paid <= COST_JOULES) {
            tag.put("input", item);
            tag.putDouble("paid", paid);
        }
    }

    public void read(CompoundTag tag) {
        ItemStack item = Utils.loadItem(tag.get("input"));
        double value = tag.getDoubleOr("paid", 0);
        if (NuclearProcessing.upgraded(item).isEmpty() || !Double.isFinite(value) || value <= 0 || value > COST_JOULES) {
            bound = ItemStack.EMPTY;
            paid = 0;
            return;
        }
        bound = item.copyWithCount(1);
        paid = value;
    }
}
