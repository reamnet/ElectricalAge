package mods.eln.nuclear;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public final class NuclearMaterialItem extends Item {
    private final boolean graded;

    NuclearMaterialItem(Properties properties, boolean graded) {
        super(properties);
        this.graded = graded;
    }

    boolean isGraded() {
        return graded;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> output, TooltipFlag flag) {
        if (graded) {
            var grade = NuclearGrade.read(stack);
            output.accept(grade.isPresent()
                ? Component.translatable("eln.nuclear.grade", grade.getAsInt())
                : Component.translatable("eln.nuclear.invalid_grade"));
        }
    }
}
