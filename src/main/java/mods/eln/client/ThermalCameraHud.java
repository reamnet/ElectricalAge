package mods.eln.client;

import mods.eln.api.Meters;
import mods.eln.generic.GenericItemUsingDamageDescriptor;
import mods.eln.item.ThermalCamera;
import mods.eln.item.ThermalCameraDescriptor;
import mods.eln.misc.Dimensions;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;

import java.io.DataInputStream;
import java.io.IOException;

import static mods.eln.i18n.I18N.tr;

/** Camera markers and ironbow legend for the server's visible temperature samples. */
final class ThermalCameraHud {
    private static ThermalCamera.Image image;
    private static long received;

    private ThermalCameraHud() {}

    static void receive(DataInputStream stream) throws IOException {
        image = ThermalCamera.read(stream);
        received = System.currentTimeMillis();
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker ticks) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null ||
            !(GenericItemUsingDamageDescriptor.getDescriptor(mc.player.getMainHandItem()) instanceof ThermalCameraDescriptor)) return;
        int top = 22;
        int left = g.guiWidth() - 18;
        if (image == null || image.getDimension() != Dimensions.id(mc.level) || System.currentTimeMillis() - received > 2500) {
            String status = tr("Thermal camera: no signal");
            g.text(mc.font, status, left + 8 - mc.font.width(status), top, 0xFFFFFFFF, true);
            return;
        }

        float cold = image.getAmbient();
        float hot = cold + 40f;
        for (ThermalCamera.Spot spot : image.getSpots()) hot = Math.max(hot, spot.getCelsius());
        Vec3 eye = mc.player.getEyePosition();
        Vec3 forward = mc.player.getViewVector(1f);
        Vec3 right = forward.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 up = right.cross(forward);
        double focal = g.guiHeight() * .5 / Math.tan(Math.toRadians(mc.options.fov().get() * .5));
        for (ThermalCamera.Spot spot : image.getSpots()) {
            Vec3 relative = Vec3.atCenterOf(spot.getPos()).subtract(eye);
            double depth = relative.dot(forward);
            if (depth < .25) continue;
            int x = (int) Math.round(g.guiWidth() * .5 + focal * relative.dot(right) / depth);
            int y = (int) Math.round(g.guiHeight() * .5 - focal * relative.dot(up) / depth);
            if (x < 0 || y < 0 || x >= g.guiWidth() || y >= g.guiHeight()) continue;
            int color = 0xB0000000 | ThermalCamera.color((spot.getCelsius() - cold) / (hot - cold));
            int radius = Math.clamp((int) (focal * .18 / depth), 2, 14);
            g.fill(x - radius, y - radius, x + radius, y + radius, color);
        }
        int height = 72;
        for (int i = 0; i < height; ++i)
            g.fill(left, top + i, left + 8, top + i + 1, 0xFF000000 | ThermalCamera.color(1f - i / (height - 1f)));
        String upper = Meters.celsius(hot);
        String lower = Meters.celsius(cold);
        g.text(mc.font, upper, left - 4 - mc.font.width(upper), top, 0xFFFFFFFF, true);
        g.text(mc.font, lower, left - 4 - mc.font.width(lower), top + height - 8, 0xFFFFFFFF, true);
    }
}
