package mods.eln.client;

import mods.eln.item.GridMap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static mods.eln.i18n.I18N.tr;

/** A north-up view of the donor survey projection, drawn from a single bounded snapshot. */
final class GridMapScreen extends Screen {
    private final GridMap.Survey survey;

    GridMapScreen(GridMap.Survey survey) {
        super(Component.literal(tr("Grid Map")));
        this.survey = survey;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        super.extractRenderState(g, mouseX, mouseY, partial);
        int size = Math.min(width - 24, height - 54);
        if (size < 32) return;
        int cx = width / 2;
        int cy = height / 2;
        int radius = size / 2;
        float scale = (radius - 3) / (float) GridMap.RANGE;
        g.fill(cx - radius, cy - radius, cx + radius, cy + radius, 0xFF151F2B);
        g.centeredText(font, title, cx, cy - radius - 17, 0xFFFFFFFF);
        g.text(font, "N", cx - radius + 6, cy - radius + 6, 0xFFD7E5EE, false);
        for (GridMap.Span span : survey.getLinks()) {
            GridMap.Point a = survey.getPoints().get(span.getA());
            GridMap.Point b = survey.getPoints().get(span.getB());
            int ax = cx + Math.round((a.getX() - survey.getPx()) * scale);
            int ay = cy + Math.round((a.getZ() - survey.getPz()) * scale);
            float dx = cx + Math.round((b.getX() - survey.getPx()) * scale) - ax;
            float dy = cy + Math.round((b.getZ() - survey.getPz()) * scale) - ay;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(ax, ay).rotate((float) Math.atan2(dy, dx));
            g.fill(0, 0, Math.max(1, (int) Math.hypot(dx, dy)), 1, 0xFFA1B4C7);
            pose.popMatrix();
        }
        g.fill(cx - 1, cy - 6, cx + 1, cy + 6, 0xFF81F7FC);
        g.fill(cx - 6, cy - 1, cx + 6, cy + 1, 0xFF81F7FC);
        GridMap.Point nearest = null;
        int best = 37;
        for (GridMap.Point point : survey.getPoints()) {
            int x = cx + Math.round((point.getX() - survey.getPx()) * scale);
            int y = cy + Math.round((point.getZ() - survey.getPz()) * scale);
            int r = switch (point.getKind()) {
                case SUBSTATION, RECLOSER -> 3;
                default -> 2;
            };
            int color = point.getAlarm() ? 0xFFF57D5E : switch (point.getKind()) {
                case STORAGE -> 0xFFF1D17B;
                case GENERATION -> 0xFF8BCDF9;
                default -> 0xFF7ACFA3;
            };
            g.fill(x - r, y - r, x + r + 1, y + r + 1, color);
            if (Math.abs(x - mouseX) > 6 || Math.abs(y - mouseY) > 6) continue;
            int dist = (x - mouseX) * (x - mouseX) + (y - mouseY) * (y - mouseY);
            if (dist < best) { best = dist; nearest = point; }
        }
        String caption = nearest != null ? tr("%1$ (%2$, %3$)", nearest.getName(), nearest.getX(), nearest.getZ())
            : survey.getPoints().isEmpty() ? tr("No loaded grid equipment nearby")
            : tr("%1$ devices, %2$ spans", survey.getPoints().size(), survey.getLinks().size());
        g.centeredText(font, Component.literal(caption), cx, cy + radius + 6, 0xFFFFFFFF);
    }

    @Override public boolean isPauseScreen() { return false; }
}
