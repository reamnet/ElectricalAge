package mods.eln.sixnode.scada;

import mods.eln.client.gui.ElnScreen;
import mods.eln.gui.ElnNodeMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Arrays;
import java.util.List;

import static mods.eln.i18n.I18N.tr;

/** The donor's five-row paged alarm and switching view, on the native equipment menu. */
public final class ScadaScreen extends ElnScreen {
    public static final int WIDTH = 328;
    public static final int HEIGHT = 236;
    private static final int ROWS = 5;
    private static final int ROW = 32;
    private static final int FIRST = 48;

    private final ScadaMonitorRender render;
    private final Button[] switchButtons = new Button[ROWS];
    private final Button[] selectButtons = new Button[ROWS];
    private final Button[] removeButtons = new Button[ROWS];
    private final Button[] readingButtons = new Button[ROWS];
    private final int[] selectedCircuits = new int[ROWS];
    private final int[] selectedReadings = new int[ROWS];
    private MonitorView view = new MonitorView(0, List.of());
    private Button prev;
    private Button next;
    private int page;
    private int refreshTicks;

    public ScadaScreen(ElnNodeMenu menu, Inventory inv, Component title, Object render) {
        super(menu, inv, title, WIDTH, HEIGHT);
        this.render = (ScadaMonitorRender) render;
    }

    @Override protected boolean fitsGuiScale() { return true; }

    @Override public void init() {
        super.init();
        field(58, 19, 111, render::getChannel, text -> render.clientSetString((byte) ScadaPart.SET_CHANNEL, text),
            tr("Wireless channel (case-sensitive). Blank disables radio reception."));
        button(242, 19, 77, () -> view.getWatching() ? tr("Alerts on") : tr("Alerts off"),
            () -> render.clientSend(ScadaMonitorElement.WATCH), tr("Notify me of new alarms while I am online."));
        for (int row = 0; row < ROWS; row++) {
            final int index = row;
            int y = FIRST + row * ROW + 5;
            readingButtons[row] = button(178, y, 20, () -> "…", () -> selectedReadings[index] += 2, tr("More readings"));
            switchButtons[row] = button(201, y, 74, () -> actionCaption(index), () -> operate(index));
            selectButtons[row] = button(278, y, 19, () -> ">", () -> selectedCircuits[index]++, tr("Next contact"));
            removeButtons[row] = button(300, y, 19, () -> "×", () -> render.action(
                ScadaMonitorElement.REMOVE, view.getRevision(), page * ROWS + index, 0, false), tr("Remove manual link"));
        }
        prev = button(8, 211, 42, () -> "<", () -> selectPage(page - 1));
        next = button(WIDTH - 50, 211, 42, () -> ">", () -> selectPage(page + 1));
        updateButtons();
    }

    @Override protected void update() {
        if (refreshTicks++ % 20 == 0) render.clientSend(ScadaMonitorElement.SNAPSHOT);
    }

    public void accept(int session, MonitorView update) {
        if (session != menu.containerId) return;
        boolean changed = view.getRevision() != update.getRevision();
        view = update;
        int validPage = Math.min(page, pages() - 1);
        if (changed || page != validPage) selectPage(validPage);
        else updateButtons();
    }

    private int pages() {
        return Math.max(1, (view.getLines().size() + ROWS - 1) / ROWS);
    }

    private void selectPage(int requested) {
        page = Math.clamp(requested, 0, pages() - 1);
        Arrays.fill(selectedCircuits, 0);
        Arrays.fill(selectedReadings, 0);
        updateButtons();
    }

    private MonitorLine line(int row) {
        int index = page * ROWS + row;
        return index < view.getLines().size() ? view.getLines().get(index) : null;
    }

    private ScadaContact contact(int row) {
        MonitorLine line = line(row);
        if (line == null || line.getControls().isEmpty()) return null;
        return line.getControls().get(Math.floorMod(selectedCircuits[row], line.getControls().size()));
    }

    private void operate(int row) {
        ScadaContact contact = contact(row);
        if (contact != null) render.action(ScadaMonitorElement.CONTROL, view.getRevision(), page * ROWS + row,
            contact.getCircuit(), !contact.getClosed());
    }

    private String actionCaption(int row) {
        ScadaContact contact = contact(row);
        if (contact == null) return "";
        return contact.getClosed() ? tr("Open %1$", contact.getLabel()) : tr("Close %1$", contact.getLabel());
    }

    private void updateButtons() {
        for (int row = 0; row < ROWS; row++) {
            MonitorLine line = line(row);
            switchButtons[row].visible = line != null && !line.getControls().isEmpty();
            readingButtons[row].visible = line != null && line.getInfo().size() > 2;
            selectButtons[row].visible = line != null && line.getControls().size() > 1;
            removeButtons[row].visible = line != null && line.getLinked();
        }
        prev.active = page > 0;
        next.active = page + 1 < pages();
    }

    @Override protected void extractDevice(GuiGraphicsExtractor g, int mx, int my, float delta) {
        label(g, 8, 24, tr("Channel"));
        String status = view.getAlarms() == 0 ? tr("All normal") : tr("%1$ alarms", view.getAlarms());
        g.text(font, status, leftPos + 175, topPos + 24, view.getAlarms() > 0 ? ERROR_TEXT : OK_TEXT, false);
        if (view.getLines().isEmpty()) {
            label(g, 10, 58, tr("Collect equipment with the SCADA Linker."));
            label(g, 10, 70, tr("A transmitter on this channel can also report nearby equipment."));
        }
        for (int row = 0; row < ROWS; row++) {
            MonitorLine line = line(row);
            if (line == null) break;
            int y = FIRST + row * ROW;
            g.fill(leftPos + 6, topPos + y, leftPos + WIDTH - 6, topPos + y + ROW - 2,
                line.getAlarm() ? 0x40ff0000 : 0x20000000);
            g.text(font, font.plainSubstrByWidth((line.getAlarm() ? "! " : "") + line.getName(), 164),
                leftPos + 10, topPos + y + 2, line.getAlarm() ? ERROR_TEXT : LABEL, false);
            List<String> info = line.getInfo();
            if (info.isEmpty()) continue;
            int offset = Math.floorMod(selectedReadings[row], info.size() + info.size() % 2);
            for (int j = offset; j < Math.min(offset + 2, info.size()); j++)
                label(g, 12, y + 12 + (j - offset) * 9, font.plainSubstrByWidth(info.get(j), 162));
        }
        label(g, 106, 217, tr("Page %1$ / %2$   ·   %3$ / 16 devices", page + 1, pages(), view.getLines().size()));
        updateButtons();
    }

    public static ElnScreen transmitter(ElnNodeMenu menu, Inventory inv, Component title, Object render) {
        ScadaTransmitterRender transmitter = (ScadaTransmitterRender) render;
        return new ElnScreen(menu, inv, title, menu.spec.width(), menu.spec.height()) {
            @Override public void init() {
                super.init();
                field(59, 18, 162, transmitter::getChannel,
                    text -> transmitter.clientSetString((byte) ScadaPart.SET_CHANNEL, text));
            }

            @Override protected void extractDevice(GuiGraphicsExtractor g, int mx, int my, float delta) {
                label(g, 8, 24, tr("Channel"));
                label(g, 8, 48, tr("Reports up to eight devices within two blocks."));
                label(g, 8, 61, tr("Blank channel disables transmission."));
            }
        };
    }
}
