package mods.eln.compat.jei;

import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mods.eln.compat.JeiPages.Ing;
import mods.eln.compat.JeiPages.ProcessingStep;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Shared layout for processing steps with multiple inputs and a displayed station. */
public final class ProcessingCategory extends AbstractRecipeCategory<ProcessingStep> {
    public static final IRecipeType<ProcessingStep> OIL = IRecipeType.create("eln", "oil_rubber", ProcessingStep.class);
    public static final IRecipeType<ProcessingStep> NUCLEAR = IRecipeType.create("eln", "nuclear_processing", ProcessingStep.class);

    public ProcessingCategory(IGuiHelper gui, IRecipeType<ProcessingStep> type, String title, ItemStack icon) {
        super(type, Component.translatable(title), gui.createDrawableItemStack(icon), 160, 66);
    }

    static void fill(IRecipeSlotBuilder slot, Ing ing) {
        slot.setStandardSlotBackground();
        for (ItemStack s : ing.items()) slot.add(s);
        for (var f : ing.fluids()) slot.addFluidStack(f.fluid(), f.mb());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder b, ProcessingStep r, IFocusGroup focuses) {
        for (int i = 0; i < r.in().size(); i++) fill(b.addInputSlot(1 + 20 * i, 6), r.in().get(i));
        b.addSlot(mezz.jei.api.recipe.RecipeIngredientRole.CRAFTING_STATION, 62, 6).add(r.machine());
        for (int i = 0; i < r.out().size(); i++) {
            var slot = b.addOutputSlot(120 + 20 * i, 6);
            fill(slot, r.out().get(i));
            slot.setOutputSlotBackground();
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder b, ProcessingStep r, IFocusGroup focuses) {
        b.addRecipeArrow().setPosition(86, 6);
        Component note = Component.translatable(r.key());
        if (r.kJ() > 0) {
            Component energy = getRecipeType() == OIL
                ? Component.translatable("jei.eln.oil.energy", String.format("%.0f", r.kJ()))
                : Component.literal(mods.eln.api.Meters.joules(1000 * r.kJ()));
            note = energy.copy().append(" ").append(note);
        }
        b.addText(note, 160, 40).setPosition(0, 26);
    }
}
