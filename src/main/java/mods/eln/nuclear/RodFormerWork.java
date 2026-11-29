package mods.eln.nuclear;

import java.util.function.DoubleUnaryOperator;
import mods.eln.misc.Utils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import static mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT;

/** A paid rod-forming operation, bound to both inputs' complete components. */
public final class RodFormerWork {
    public static final double COST_JOULES = 80_000;
    private static final int SAVE_VERSION = 1;

    private final double cost;
    private ItemStack boundBlank = ItemStack.EMPTY;
    private ItemStack boundConcentrate = ItemStack.EMPTY;
    private double paid;

    public RodFormerWork() {
        this(COST_JOULES);
    }

    public RodFormerWork(double costJoules) {
        if (!Double.isFinite(costJoules) || costJoules <= 0) {
            throw new IllegalArgumentException("Work cost must be finite and positive: " + costJoules);
        }
        cost = costJoules;
    }

    public double paidJoules() {
        return paid;
    }

    public double costJoules() {
        return cost;
    }

    public double progress() {
        return paid / cost;
    }

    /** Runs on the server thread after the native machine has booked the electrical step. */
    public void tick(Container inventory, boolean enabled, double maxRequest, DoubleUnaryOperator takeJoules) {
        invalidateChangedInputs(inventory);
        if (!enabled) return;

        ItemStack blank = inventory.getItem(BLANK_SLOT);
        ItemStack concentrate = inventory.getItem(CONCENTRATE_SLOT);
        ItemStack product = RodFormerRecipe.assemble(blank, concentrate);
        if (!hasSpace(inventory, product)) return;

        if (paid < cost) {
            if (!Double.isFinite(maxRequest) || maxRequest <= 0) return;
            if (paid == 0) {
                boundBlank = blank.copyWithCount(1);
                boundConcentrate = concentrate.copyWithCount(1);
            }
            double remaining = cost - paid;
            double requested = Math.min(maxRequest, remaining);
            double delivered = takeJoules.applyAsDouble(requested);
            if (!bindingsMatch(inventory)) {
                cancel();
                return;
            }
            if (!Double.isFinite(delivered) || delivered <= 0 || delivered > requested) return;
            paid = delivered == remaining ? cost : Math.min(cost, paid + delivered);
        }
        // Matching inputs imply the same product. An output obstruction retains fully paid work.
        if (paid < cost || !hasSpace(inventory, product)) return;

        ItemStack output = inventory.getItem(OUTPUT_SLOT);
        ItemStack next = output.isEmpty() ? product : output.copyWithCount(output.getCount() + product.getCount());
        cancel();
        inventory.removeItem(BLANK_SLOT, 1);
        inventory.removeItem(CONCENTRATE_SLOT, 1);
        inventory.setItem(OUTPUT_SLOT, next);
        inventory.setChanged();
    }

    void invalidateChangedInputs(Container inventory) {
        if (!boundBlank.isEmpty() && !bindingsMatch(inventory)) cancel();
    }

    private boolean bindingsMatch(Container inventory) {
        return !boundBlank.isEmpty() && !boundConcentrate.isEmpty()
            && ItemStack.isSameItemSameComponents(boundBlank, inventory.getItem(BLANK_SLOT))
            && ItemStack.isSameItemSameComponents(boundConcentrate, inventory.getItem(CONCENTRATE_SLOT));
    }

    static boolean hasSpace(Container inventory, ItemStack product) {
        ItemStack output = inventory.getItem(OUTPUT_SLOT);
        return NuclearProcessing.acceptsOutput(output, product)
            && output.getCount() + product.getCount() <= inventory.getMaxStackSize(product);
    }

    private void cancel() {
        boundBlank = ItemStack.EMPTY;
        boundConcentrate = ItemStack.EMPTY;
        paid = 0;
    }

    public void write(CompoundTag tag) {
        tag.remove("version");
        tag.remove("blank");
        tag.remove("concentrate");
        tag.remove("cost");
        tag.remove("paid");
        if (paid <= 0) return;
        var blank = Utils.saveItem(boundBlank);
        var concentrate = Utils.saveItem(boundConcentrate);
        if (blank == null || concentrate == null) return;
        tag.putInt("version", SAVE_VERSION);
        tag.put("blank", blank);
        tag.put("concentrate", concentrate);
        tag.putDouble("cost", cost);
        tag.putDouble("paid", paid);
    }

    public void read(CompoundTag tag) {
        cancel();
        if (!(tag.get("version") instanceof IntTag version) || version.value() != SAVE_VERSION
            || !(tag.get("cost") instanceof DoubleTag savedCost) || savedCost.value() != cost
            || !(tag.get("paid") instanceof DoubleTag savedPaid)) return;
        double value = savedPaid.value();
        if (!Double.isFinite(value) || value <= 0 || value > cost) return;

        ItemStack blank = Utils.loadItem(tag.get("blank"));
        ItemStack concentrate = Utils.loadItem(tag.get("concentrate"));
        if (!RodFormerRecipe.acceptsBlank(blank) || !RodFormerRecipe.acceptsConcentrate(concentrate)) return;
        boundBlank = blank.copyWithCount(1);
        boundConcentrate = concentrate.copyWithCount(1);
        paid = value;
    }
}
