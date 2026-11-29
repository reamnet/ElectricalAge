package mods.eln.nuclear;

import net.minecraft.world.item.ItemStack;

/** Component-aware operations for the fictional concentrate processor. */
public final class NuclearProcessing {
    private NuclearProcessing() {
    }

    /** One valid concentrate upgrades by one grade; unrelated item components are retained. */
    public static ItemStack upgraded(ItemStack input) {
        if (input.isEmpty() || !input.is(NuclearContent.CONCENTRATE.get())) return ItemStack.EMPTY;
        var grade = NuclearGrade.read(input);
        if (grade.isEmpty() || grade.getAsInt() >= NuclearGrade.MAX) return ItemStack.EMPTY;
        ItemStack output = input.copyWithCount(1);
        output.set(NuclearGrade.COMPONENT.get(), grade.getAsInt() + 1);
        return output;
    }

    /** True only when the complete single-item product can fit without losing stack components. */
    public static boolean acceptsOutput(ItemStack outputSlot, ItemStack product) {
        if (product.isEmpty() || product.getCount() != 1) return false;
        if (outputSlot.isEmpty()) return product.getMaxStackSize() >= 1;
        return ItemStack.isSameItemSameComponents(outputSlot, product)
            && outputSlot.getCount() < outputSlot.getMaxStackSize();
    }
}
