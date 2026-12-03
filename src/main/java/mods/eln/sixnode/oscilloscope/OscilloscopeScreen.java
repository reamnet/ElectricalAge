package mods.eln.sixnode.oscilloscope;

import mods.eln.api.Meters;
import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static mods.eln.i18n.I18N.tr;

public final class OscilloscopeScreen extends ElnScreen {
    private final OscilloscopeRender scope;

    public OscilloscopeScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title, 220, 84);
        scope = (OscilloscopeRender) render;
    }

    @Override protected void init() {
        super.init();
        button(8, 12, 204, () -> tr("Time across screen: %1$ s",
            Meters.number(OscilloscopeDescriptor.Companion.getTIME_BASES()[scope.getTimeBase()])),
            () -> scope.clientSend(OscilloscopeElement.NEXT_TIME_BASE));
        button(8, 34, 99, () -> scope.getRunning() ? tr("Hold") : tr("Run"),
            () -> scope.clientSend(OscilloscopeElement.TOGGLE_RUN));
        button(113, 34, 99, () -> tr("Clear"), () -> scope.clientSend(OscilloscopeElement.CLEAR));
    }

    @Override protected void extractDevice(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        label(g, 8, 60, tr("CH1: %1$ full scale", Meters.volts(scope.getScales()[0])));
        label(g, 8, 72, tr("CH2: %1$ full scale", Meters.volts(scope.getScales()[1])));
    }
}
