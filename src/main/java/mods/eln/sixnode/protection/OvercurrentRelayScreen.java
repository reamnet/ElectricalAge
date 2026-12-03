package mods.eln.sixnode.protection;

import mods.eln.api.Meters;
import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static mods.eln.i18n.I18N.tr;
import static mods.eln.sixnode.protection.OvercurrentRelayElement.*;

public final class OvercurrentRelayScreen extends ElnScreen {
    private final OvercurrentRelayRender relay;

    public OvercurrentRelayScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title, 248, 156);
        relay = (OvercurrentRelayRender) render;
    }

    @Override protected void init() {
        super.init();
        RelayDisplay data = relay.getDisplay();
        numeric(8, 46, SET_PICKUP, data::getPickup, tr("Pickup (A), 0 uses 40 A"));
        numeric(126, 46, SET_TMS, data::getTms, tr("Time multiplier or definite-time seconds"));
        numeric(8, 79, SET_INSTANT, data::getInstantaneous, tr("Instantaneous multiple, 0 disables it"));
        numeric(126, 79, SET_DELAY, data::getDelay, tr("Delay before a reclose (s)"));
        button(8, 112, 110, () -> tr("Curve: %1$", data.getCurve().getShortName()), () -> relay.clientSend(NEXT_CURVE));
        button(126, 112, 110, () -> tr("Reclose attempts: %1$", data.getShots()), () -> relay.clientSend(NEXT_SHOTS));
        button(8, 134, 228, () -> data.getState() == OvercurrentRelayLogic.State.CLOSED ? tr("Open") : tr("Close / reset trip"),
            () -> relay.clientSend(OPERATE));
    }

    private void numeric(int x, int y, byte action, java.util.function.DoubleSupplier value, String hint) {
        field(x, y, 110, () -> Double.toString(value.getAsDouble()), input -> {
            try { relay.clientSetDouble(action, Double.parseDouble(input)); }
            catch (NumberFormatException ignored) { }
        }, hint);
    }

    @Override protected void extractDevice(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        RelayDisplay data = relay.getDisplay();
        label(g, 8, 16, data.getLocked() ? tr("Padlocked open") : OvercurrentRelayKt.relayStateName(data.getState()));
        label(g, 126, 16, tr("Current: %1$", Meters.amps(data.getCurrent())));
        label(g, 8, 34, tr("Pickup (A)"));
        label(g, 126, 34, tr("Time multiplier"));
        label(g, 8, 67, tr("Instant trip (×)"));
        label(g, 126, 67, tr("Reclose delay (s)"));
        if (data.getLastTrip() > 0) label(g, 8, 100, tr("Last trip: %1$", Meters.amps(data.getLastTrip())));
    }
}
