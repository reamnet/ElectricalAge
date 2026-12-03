package mods.eln.transparentnode.energyconverter;

import mods.eln.client.gui.EaSlider;
import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import static mods.eln.i18n.I18N.tr;

/** EA -> Forge Energy converter (P4b; layout gui/energy_converter.json): the input power limit. */
public class EnergyConverterScreen extends ElnScreen {
    final EnergyConverterElnToOtherRender render;
    EaSlider limit;

    public EnergyConverterScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu, inventory, title);
        this.render = (EnergyConverterElnToOtherRender) render;
    }

    @Override
    protected void init() {
        super.init();
        limit = slider("limit", 0, 1, 0.01, render.inPowerFactor,
            v -> Component.literal(tr("Input power is limited to %1$", mods.eln.api.Meters.watts(v * render.inPowerMax))),
            v -> render.clientSendFloat(EnergyConverterElnToOtherElement.setInPowerFactor, (float) v));
        text("demand", () -> tr("FE demand: %1$   Input: %2$",
            mods.eln.api.Meters.watts(render.demand), mods.eln.api.Meters.watts(render.watts)));
        text("buffer", () -> tr("Reserve: %1$ FE", render.bufferedFe));
        render.hasChanges = false;
    }

    @Override
    protected void update() {
        if (render.hasChanges) {
            limit.setFromDevice(render.inPowerFactor);
            render.hasChanges = false;
        }
        limit.refreshLabel();
    }
}
