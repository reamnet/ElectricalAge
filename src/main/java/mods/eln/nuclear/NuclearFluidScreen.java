package mods.eln.nuclear;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class NuclearFluidScreen extends AbstractContainerScreen<NuclearFluidMenu> {
    private NuclearFluidControls controls;

    public NuclearFluidScreen(NuclearFluidMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 314, 180);
    }

    @Override protected void init() {
        super.init();
        controls = new NuclearFluidControls(leftPos, topPos + 28, false, this::addRenderableWidget, value ->
            ClientPacketDistributor.sendToServer(new NuclearBoardMenu.Request(menu.containerId, menu.session(),
                NuclearOperatorCommand.FLUID_ACTION.ordinal(), value)));
        controls.refresh(menu.readings(), menu.authorized(), false, false);
    }

    @Override protected void containerTick() {
        super.containerTick();
        controls.refresh(menu.readings(), menu.authorized(), false, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + 314, topPos + 180, 0xff566360);
        graphics.fill(leftPos + 4, topPos + 4, leftPos + 310, topPos + 176, 0xff202c2c);
        graphics.fill(leftPos + 8, topPos + 22, leftPos + 306, topPos + 24, 0xffa27a50);
        graphics.fill(leftPos + 8, topPos + 157, leftPos + 306, topPos + 173, 0xff303d3b);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, 10, 10, 0xffe8ded0, false);
        var reading = menu.readings();
        NuclearFluidControls.labels(graphics, font, 28, reading);
        var feedback = menu.feedback();
        var status = feedback != null ? feedback.text()
            : Component.literal(!menu.authorized() ? "Read-only" : reading.remote() ? "Remote operation selected" : "Local operation authorized");
        graphics.text(font, status, 10, 162, feedback != null && feedback != NuclearCommandFeedback.ACCEPTED ? 0xffff8c82 : 0xffb4c4c3, false);
    }
}
