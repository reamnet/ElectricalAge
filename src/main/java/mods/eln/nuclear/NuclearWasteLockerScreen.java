package mods.eln.nuclear;

import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.layout.Layout;
import mods.eln.nuclear.hazard.NuclearWasteMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class NuclearWasteLockerScreen extends AbstractContainerScreen<NuclearWasteMenu> {
    private final Layout.Result layout;

    public NuclearWasteLockerScreen(NuclearWasteMenu menu, Inventory player, Component title) {
        this(menu, player, title, NuclearWasteMenu.layout());
    }

    private NuclearWasteLockerScreen(NuclearWasteMenu menu, Inventory player, Component title, Layout.Result layout) {
        super(menu, player, title, layout.width(), layout.height());
        this.layout = layout;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ElnScreen.PANEL, leftPos, topPos, imageWidth, imageHeight);
        for (var slot : menu.slots) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ElnScreen.SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        var label = layout.get("text", "title");
        var text = Language.getInstance().getVisualOrder(font.substrByWidth(title, label.w()));
        graphics.text(font, text, label.x(), label.y(), ElnScreen.LABEL, false);
    }
}
