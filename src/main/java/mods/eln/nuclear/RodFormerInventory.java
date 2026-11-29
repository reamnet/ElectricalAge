package mods.eln.nuclear;

import mods.eln.node.transparent.TransparentNodeElement;
import mods.eln.node.transparent.TransparentNodeElementInventory;
import net.minecraft.world.item.ItemStack;

/**
 * Sided automation inventory of a powered rod former. Every face may insert the valid item for either
 * input slot and extract only the formed rod; the inputs stay bound for work. A null host is supported
 * for inventory-only use (the transparent-node bookkeeping is skipped).
 */
public final class RodFormerInventory extends TransparentNodeElementInventory {

    public RodFormerInventory(TransparentNodeElement host) {
        super(RodFormerRecipe.SLOT_COUNT, 64, host);
    }

    /** The valid item for an input slot; the output slot takes no inserts. Menu slots reuse these predicates. */
    public static boolean validForSlot(int slot, ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return switch (slot) {
            case RodFormerRecipe.BLANK_SLOT -> RodFormerRecipe.acceptsBlank(stack);
            case RodFormerRecipe.CONCENTRATE_SLOT -> RodFormerRecipe.acceptsConcentrate(stack);
            default -> false;
        };
    }

    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        return new int[]{RodFormerRecipe.BLANK_SLOT, RodFormerRecipe.CONCENTRATE_SLOT, RodFormerRecipe.OUTPUT_SLOT};
    }

    @Override
    public boolean canInsertItem(int slot, ItemStack stack, int side) {
        return validForSlot(slot, stack);
    }

    @Override
    public boolean canExtractItem(int slot, ItemStack stack, int side) {
        return slot == RodFormerRecipe.OUTPUT_SLOT && stack != null && stack.is(NuclearContent.FUEL_ROD.get());
    }
}
