package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.NuclearReactorContent;
import net.minecraft.world.item.ItemStack;

/** Shared stack predicate for the sealed waste container's sole input. Read-only: never mutates the stack. */
public final class NuclearWasteInputs {
    private NuclearWasteInputs() {
    }

    /**
     * A valid nonempty stack is exactly the spent assembly, carries no nuclear grade component value
     * and is no higher than its maximum stack size.
     */
    public static boolean accepts(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!stack.is(NuclearReactorContent.SPENT_ASSEMBLY.get())) return false;
        if (stack.get(NuclearGrade.COMPONENT.get()) != null) return false;
        return stack.getCount() <= stack.getMaxStackSize();
    }
}
