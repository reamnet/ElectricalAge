package mods.eln.transparentnode.standby;

import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import mods.eln.misc.Utils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import static mods.eln.i18n.I18N.tr;

/** Native controls publish settings only; fuel remains server-owned. */
public final class BackupScreen extends ElnScreen {
    private final BackupRender render;
    private final boolean generator;
    private final boolean diesel;
    public BackupScreen(ElnNodeMenu menu, Inventory inventory, Component title, Object render) {
        super(menu,inventory,title,menu.spec.width(),menu.spec.height());
        this.render=(BackupRender)render;
        generator=this.render.getCabinet().getGenerator();
        diesel=generator && this.render.getCabinet().getTier().getDiesel()!=null;
    }
    @Override protected void init() {
        super.init();
        button(8,92,304,()->{
            int mode=render.getDisplay().getMode();
            if(!generator)return mode==0?tr("Transfer switch enabled"):tr("Transfer switch disabled");
            return switch(mode) {
                case 0 -> tr("Mode: Auto"); case 1 -> tr("Mode: Manual run");
                case 3 -> tr("Mode: Battery charging"); default -> tr("Mode: Off");
            };
        },()->render.clientSendId((byte)82));
        if (!diesel) {
            field(8,122,128,()->Double.toString(render.getDisplay().getTarget()),text->{
                try { render.setVoltage(Double.parseDouble(text)); } catch(NumberFormatException ignored) { }
            },tr("Rated voltage: 12 to 51200 V; match both supplies"));
            button(144,118,80,()->tr("120 V"),()->render.setVoltage(120));
            button(232,118,80,()->tr("240 V"),()->render.setVoltage(240));
        }
        field(8,152,304,()->render.getDisplay().getChannel(),render::setChannel,
            tr("Wireless start channel (case-sensitive); blank disables remote starting"));
        button(8,generator ? 178 : 172,generator ? 304 : 148,()->generator?tr("Reset protection"):tr("Reset linked generator"),()->render.clientSendId((byte)83));
        if (!generator) {
            button(164,172,148,()->switch (render.getDisplay().getTransferMode()) {
                case 1 -> tr("Mode: Mains");
                case 2 -> tr("Mode: Backup");
                case 3 -> tr("Mode: Off");
                default -> tr("Mode: Auto");
            },()->render.clientSendId((byte)84));
            field(8,216,96,()->Double.toString(render.getDisplay().getTolerance() * 100.0),
                text -> transferSetting(0,text,.01),tr("Voltage tolerance (%)"));
            field(112,216,96,()->Double.toString(render.getDisplay().getTransferDelay()),
                text -> transferSetting(1,text,1),tr("Transfer delay (s)"));
            field(216,216,96,()->Double.toString(render.getDisplay().getRetransferDelay()),
                text -> transferSetting(2,text,1),tr("Return delay (s)"));
        }
    }
    private void transferSetting(int setting, String input, double scale) {
        try { render.setTransferSetting(setting, Double.parseDouble(input) * scale); }
        catch (NumberFormatException ignored) { }
    }
    @Override protected void extractDevice(GuiGraphicsExtractor g,int mx,int my,float delta) {
        BackupDisplay d=render.getDisplay();
        label(g,8,22,BackupDisplayKt.backupStatus(d.getStatus()));
        if(generator) {
            label(g,8,38,tr(diesel ? "Diesel: %1$ / %2$ mB" : "Gasoline: %1$ / %2$ mB",(int)d.getFuel(),render.getCabinet().getTier().getTankMb()));
            if (diesel) label(g,8,122,tr("400 V distribution or dedicated managed battery charging"));
            label(g,8,54,tr("Rated: %1$ V / %2$ W",(int)d.getTarget(),(int)Math.min(render.getCabinet().getTier().getWatts(),d.getTarget()*render.getCabinet().getTier().getAmps())));
        } else {
            label(g,8,38,tr("Mains: %1$",Utils.plotVolt("",d.getMains()).trim()));
            label(g,8,54,tr("Generator: %1$",Utils.plotVolt("",d.getBackup()).trim()));
        }
        label(g,8,70,tr("Out: %1$ / %2$",Utils.plotVolt("",d.getOutput()).trim(),Utils.plotPower("",d.getWatts()).trim()));
        label(g,8,generator ? 208 : 194,d.getChannel().isBlank()?tr("Wireless start: unlinked"):d.getRequest()?tr("Wireless start: requested"):tr("Wireless start: ready"));
        if(!generator && !d.getResetResult().isEmpty())label(g,8,205,switch(d.getResetResult()) {
            case "RESET" -> tr("Reset complete: %1$",d.getResetCount());
            case "READY" -> tr("Linked generator ready");
            case "MISSING" -> tr("No linked generator loaded");
            default -> tr("Set a sync channel first");
        });
        if (generator) label(g,8,240,tr("Wireless control; electrical power still needs cables."));
        else {
            label(g,8,235,tr("Tolerance (%)"));
            label(g,112,235,tr("Transfer (s)"));
            label(g,216,235,tr("Return (s)"));
        }
    }
}
