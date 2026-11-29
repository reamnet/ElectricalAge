package mods.eln.nuclear;

import mods.eln.api.Meters;
import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Presentation for the rod former; the node retains authority over work and slots. */
public final class RodFormerScreen extends ElnScreen {
    private final RodFormerRender device;

    public RodFormerScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title);
        device = (RodFormerRender) render;
    }

    @Override protected void init() {
        super.init();
        text("blank", () -> Component.translatable("eln.nuclear.former.blank").getString());
        text("concentrate", () -> Component.translatable("eln.nuclear.former.concentrate").getString());
        text("rod", () -> Component.translatable("eln.nuclear.former.rod").getString());
        text("status", () -> Component.translatable("eln.nuclear.former." +
            device.display().state().name().toLowerCase(java.util.Locale.ROOT)).getString());
        text("power", () -> Component.translatable("eln.nuclear.former.power",
            Meters.watts(device.display().watts())).getString());
        progress("work", () -> device.display().progress());
    }
}
