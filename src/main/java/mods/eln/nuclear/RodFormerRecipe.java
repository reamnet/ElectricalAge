package mods.eln.nuclear;

import net.minecraft.world.item.ItemStack;

/** The server-side material contract for a powered rod former. */
public final class RodFormerRecipe {
    public static final int BLANK_SLOT = 0;
    public static final int CONCENTRATE_SLOT = 1;
    public static final int OUTPUT_SLOT = 2;
    public static final int SLOT_COUNT = 3;

    private RodFormerRecipe() {
    }

    public static boolean acceptsBlank(ItemStack stack) {
        return !stack.isEmpty() && stack.is(NuclearContent.ROD_BLANK.get());
    }

    public static boolean acceptsConcentrate(ItemStack stack) {
        return concentrateGrade(stack) != 0;
    }

    /** A fresh single rod of the concentrate's grade. Matching never consumes either input. */
    public static ItemStack assemble(ItemStack blank, ItemStack concentrate) {
        int grade = concentrateGrade(concentrate);
        if (grade == 0 || !acceptsBlank(blank)) {
            return ItemStack.EMPTY;
        }
        ItemStack rod = NuclearContent.FUEL_ROD.toStack();
        rod.set(NuclearGrade.COMPONENT.get(), grade);
        return rod;
    }

    private static int concentrateGrade(ItemStack stack) {
        return stack.is(NuclearContent.CONCENTRATE.get()) ? NuclearGrade.read(stack).orElse(0) : 0;
    }
}
