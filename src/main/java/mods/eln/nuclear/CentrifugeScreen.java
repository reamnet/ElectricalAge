package mods.eln.nuclear;

import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Input and output slots use the shared EA menu layout. */
public final class CentrifugeScreen extends ElnScreen {
    private final CentrifugeRender device;
    public CentrifugeScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title, 176, 166); device = (CentrifugeRender) render;
    }
    @Override protected void extractDevice(GuiGraphicsExtractor g, int mx, int my, float dt) {
        label(g, 8, 20, Component.translatable(device.enabled ? "eln.nuclear.enabled" : "eln.nuclear.stopped").getString());
        label(g, 8, 34, Component.translatable("eln.nuclear.progress", (int)(100 * device.paid / CentrifugeWork.COST_JOULES)).getString());
        label(g, 8, 48, Component.translatable("eln.nuclear.power", (int)device.watts).getString());
    }
}
