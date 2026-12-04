package mods.eln.transparentnode.renewable;

import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import mods.eln.misc.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static mods.eln.i18n.I18N.tr;

/** Native 26.3 solar controls, fed by element publication packets. */
public final class SolarScreen extends ElnScreen {
    private final RenewableRender render;
    private final boolean hybrid;
    private final ApsInverter profile;
    public SolarScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title, 300, 238);
        this.render = (RenewableRender) render;
        hybrid = this.render.getRenewable().getKind() == RenewableKind.HYBRID;
        profile = this.render.getRenewable().getProfile();
    }
    @Override protected void init() {
        super.init();
        button(8, 88, 284, () -> render.getDisplay().getEnabled() ? tr("Controller: On") : tr("Controller: Off"),
            () -> render.clientSendId((byte) 81));
        if (profile != null) {
            if (profile.getManaged()) {
                button(8, 116, 284, () -> switch (render.getDisplay().getPriority()) {
                    case 1 -> tr("Mode: Self-use");
                    case 2 -> tr("Mode: Off-grid");
                    case 3 -> tr("Mode: Export PV");
                    default -> tr("Mode: Backup");
                }, () -> render.clientSendId((byte) 82));
                field(8, 147, 284, () -> render.getDisplay().getChannel(), render::setChannel, tr("Standby generator channel"));
                button(8, 176, 284, () -> tr("Reset protection"), () -> render.clientSendId((byte) 85));
            }
            return;
        }
        field(8, 116, 174, () -> Double.toString(render.getDisplay().getTarget()), text -> {
            try { render.setVoltage(Double.parseDouble(text)); } catch (NumberFormatException ignored) { }
        }, hybrid ? tr("Output must be 120 or 240 V") : tr("Output voltage: 12 to 3200 V"));
        if (hybrid) {
            button(8, 140, 284, () -> SolarDisplayKt.priorityText(render.getDisplay().getPriority()), () -> render.clientSendId((byte) 82));
            button(8, 166, 138, () -> tr("120 V output"), () -> render.setVoltage(120));
            button(154, 166, 138, () -> tr("240 V output"), () -> render.setVoltage(240));
        } else {
            button(8, 140, 284, () -> render.getDisplay().getGridFeed() ? tr("Output mode: Grid feed") : tr("Output mode: Regulated supply"),
                () -> render.clientSendId((byte) 83));
        }
    }
    @Override protected void extractDevice(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        SolarDisplay d = render.getDisplay();
        label(g, 8, 22, SolarDisplayKt.solarStatus(d.getStatus()));
        label(g, 8, 36, tr("Solar: %1$ / %2$", Utils.plotVolt("", d.getPv()), Utils.plotPower("", d.getPvWatts())));
        label(g, 8, 48, hybrid
            ? d.getFeedWatts() > 1 ? tr("Grid feed: %1$", Utils.plotPower("",d.getFeedWatts()))
                : tr("Grid input: %1$ / %2$", Utils.plotVolt("", d.getGrid()), Utils.plotPower("", d.getGridWatts()))
            : tr("Grid feed: %1$; total %2$ kWh", Utils.plotPower("", d.getFeedWatts()), String.format(java.util.Locale.ROOT, "%.3f", d.getFedJoules() / 3.6e6)));
        label(g, 8, 60, tr("Out: %1$ / %2$", Utils.plotVolt("", d.getOutput()), Utils.plotPower("", d.getWatts())));
        label(g, 8, 74, profile != null && profile.getManaged()
            ? tr("Battery DC: %1$", Utils.plotVolt("", d.getBatteryVolts()))
            : tr("DC link: %1$ / 5000 J", (int) d.getEnergy()));
        if (profile != null) {
            label(g, 8, 206, tr("%1$ V output / %2$ W maximum", (int)profile.getVoltage(), (int)profile.getRating()));
            return;
        }
        label(g, 8, 198, tr("Blue: PV+; black: PV-; orange: out"));
        label(g, 8, 212, hybrid ? tr("Dark blue: optional grid input") : tr("Grid feed follows a live bus at 80-110% nominal."));
    }
}
