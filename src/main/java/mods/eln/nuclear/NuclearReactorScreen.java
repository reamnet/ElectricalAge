package mods.eln.nuclear;

import mods.eln.api.Meters;
import mods.eln.client.gui.ElnLayouts;
import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.layout.Layout;
import mods.eln.nuclear.NuclearReactorControls.Action;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Objects;

public final class NuclearReactorScreen extends AbstractContainerScreen<NuclearReactorMenu> {
    private final Layout.Result layout;
    private Button start;
    private Button stop;

    public NuclearReactorScreen(NuclearReactorMenu menu, Inventory inventory, Component title) {
        this(menu, inventory, title, layout(menu));
    }

    private NuclearReactorScreen(NuclearReactorMenu menu, Inventory inventory, Component title, Layout.Result layout) {
        super(menu, inventory, title, layout.width(), layout.height());
        this.layout = layout;
    }

    private static Layout.Result layout(NuclearReactorMenu menu) {
        String name = menu.inventoryAccess() ? "nuclear_reactor" : "nuclear_control_panel";
        return Layout.layout(Objects.requireNonNull(ElnLayouts.json(name), name), Minecraft.getInstance().font::width);
    }

    @Override
    protected void init() {
        super.init();
        start = button("start", Action.START);
        stop = button("stop", Action.STOP);
        refreshButtons();
    }

    private Button button(String id, Action action) {
        var r = layout.get("button", id);
        return addRenderableWidget(Button.builder(Component.translatable("eln.nuclear.reactor." + id), ignored -> send(action))
            .bounds(leftPos + r.x(), topPos + r.y(), r.w(), r.h()).build());
    }

    private void send(Action action) {
        if (!menu.inventoryAccess() && minecraft.level != null
            && minecraft.level.getBlockEntity(menu.accessPos()) instanceof NuclearPanelEntity panel) {
            panel.press(action);
        }
        ClientPacketDistributor.sendToServer(new NuclearReactorControls.Request(menu.containerId, menu.session(), action.wireId()));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    private void refreshButtons() {
        var status = menu.status();
        stop.active = menu.mayControl() && status.available();
        start.active = stop.active && menu.display() != NuclearDisplayState.EMERGENCY && (status.state() == NuclearReactorState.OFF || status.state() == NuclearReactorState.DAMAGED);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xff22292e);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, 0xff4b5e65);
        graphics.fill(leftPos + 4, topPos + 4, leftPos + imageWidth - 4, topPos + 16, 0xff293940);
        graphics.fill(leftPos + 4, topPos + 17, leftPos + imageWidth - 4, topPos + 29, 0xff30494e);
        graphics.fill(leftPos + 4, topPos + 30, leftPos + imageWidth - 4, topPos + 67, 0xff253339);
        graphics.fill(leftPos + 4, topPos + imageHeight - 3, leftPos + imageWidth - 4, topPos + imageHeight - 2, 0xffac7e47);
        for (var slot : menu.slots) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, ElnScreen.SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        var status = menu.status();
        text(graphics, "title", title);
        var link = menu.linkState();
        text(graphics, "state", menu.inventoryAccess() || link == NuclearPanelEntity.Link.LINKED
            ? menu.display().text() : link.text());
        if (status.available()) {
            reading(graphics, "work", status.remainingWork());
            reading(graphics, "shell", Meters.kelvin(status.shellKelvin()));
            reading(graphics, "water", Math.round(100 * status.water()));
            reading(graphics, "steam", Meters.number(status.steamMbPerSecond()));
            reading(graphics, "damage", status.damage());
        }
        if (!menu.inventoryAccess() && menu.mayControl() && link == NuclearPanelEntity.Link.LINKED) {
            var target = menu.controllerPos();
            text(graphics, "link", Component.translatable("eln.nuclear.link.coordinates", target.getX(), target.getY(), target.getZ()));
        }
        if (menu.inventoryAccess()) {
            reading(graphics, "fuel");
            reading(graphics, "spent");
            text(graphics, "inventory", playerInventoryTitle);
        }
    }

    private void reading(GuiGraphicsExtractor graphics, String id, Object... args) {
        text(graphics, id, Component.translatable("eln.nuclear.reactor." + id, args));
    }

    private void text(GuiGraphicsExtractor graphics, String id, Component text) {
        var r = layout.get("text", id);
        String value = text.getString();
        if (font.width(value) > r.w()) value = font.plainSubstrByWidth(value, r.w() - font.width("…")) + "…";
        graphics.text(font, value, r.x(), r.y(), 0xffe6ece9, false);
    }
}
