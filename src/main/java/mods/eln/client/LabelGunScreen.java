package mods.eln.client;

import mods.eln.Eln;
import mods.eln.item.LabelGunDescriptor;
import mods.eln.network.ElnNet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import static mods.eln.i18n.I18N.tr;

/** Uses the donor editor's one-label interaction with the native screen widgets. */
final class LabelGunScreen extends Screen {
    private final String initial;
    private EditBox box;

    private LabelGunScreen(String initial) {
        super(Component.literal(tr("Label Gun")));
        this.initial = initial;
    }

    static void open(String initial) {
        Minecraft.getInstance().gui.setScreen(new LabelGunScreen(initial));
    }

    @Override protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 26;
        box = addRenderableWidget(new EditBox(font, x, y, 200, 20, title));
        box.setMaxLength(LabelGunDescriptor.MAX_LABEL);
        box.setValue(initial);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.literal(tr("Save")), b -> save()).bounds(x, y + 28, 96, 20).build());
        addRenderableWidget(Button.builder(Component.literal(tr("Cancel")), b -> onClose()).bounds(x + 104, y + 28, 96, 20).build());
    }

    private void save() {
        var bytes = new ByteArrayOutputStream();
        try (var out = new DataOutputStream(bytes)) {
            out.writeByte(Eln.packetLabelGunText);
            out.writeUTF(LabelGunDescriptor.clean(box.getValue()));
            ElnNet.sendToServer(bytes);
            onClose();
        } catch (IOException e) {
            throw new IllegalStateException("Could not encode a label", e);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        g.centeredText(font, title, width / 2, height / 2 - 42, 0xFFFFFFFF);
    }

    @Override public boolean isPauseScreen() { return false; }
}
