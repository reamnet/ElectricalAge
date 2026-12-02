package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearReactorContent;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteReleaseTest {
    @Test
    void emptyChamberDrainsSilentlyAndCannotEmitAgain() {
        var bin = new NuclearWasteBin(() -> false, () -> fail("Removal must not publish inventory"));
        assertTrue(bin.takeForRelease().isEmpty());
        assertTrue(bin.takeForRelease().isEmpty());
    }

    @Test
    void releaseConsumesTheChamberAndHandsOutACopyOfItsSavedStack() {
        var bin = new NuclearWasteBin(() -> false, () -> fail("Removal must not publish inventory"));
        // The JUnit bootstrap registers items before the world binds their default component prototypes.
        var components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build();
        var source = new ItemStack(Holder.direct(NuclearReactorContent.SPENT_ASSEMBLY.get(), components), 2);
        source.set(DataComponents.CUSTOM_NAME, Component.literal("Stored assembly"));
        var saved = new NuclearWasteContents(source);
        bin.restore(saved);

        var released = bin.takeForRelease();
        assertTrue(ItemStack.matches(source, released));
        released.setCount(1);
        released.remove(DataComponents.CUSTOM_NAME);
        assertTrue(ItemStack.matches(source, saved.stack()));
        assertEquals(2, source.getCount());
        assertTrue(bin.takeForRelease().isEmpty());
    }
}
