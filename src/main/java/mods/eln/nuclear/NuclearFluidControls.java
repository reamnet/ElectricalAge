package mods.eln.nuclear;

import mods.eln.client.gui.EaSlider;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** Common layout and authoritative selected-state behavior for both native operator screens. */
final class NuclearFluidControls {
    private static final int TEXT = 0xffe8ded0, WATER = 0xff8dceff, STEAM = 0xffffb378,
        GREEN = 0xff9ed4a7, AMBER = 0xffffc789;
    private final Button[] opens = new Button[2], closes = new Button[2], links = new Button[2], unlinks = new Button[2];
    private final EaSlider[] positions = new EaSlider[2];
    private final Button local, remote;
    private final boolean board;

    NuclearFluidControls(int left, int top, boolean board, Consumer<AbstractWidget> add, IntConsumer send) {
        this.board = board;
        local = button(add, "Local", left + 10, top, 65, () -> send.accept(NuclearFluidModule.LOCAL_MODE));
        remote = button(add, "Remote", left + 80, top, 65, () -> send.accept(NuclearFluidModule.REMOTE_MODE));
        if (board) {
            links[0] = button(add, "Link module", left + 160, top, 80, () -> send.accept(NuclearFluidModule.LINK_MODULE));
            unlinks[0] = button(add, "Unlink", left + 244, top, 60, () -> send.accept(NuclearFluidModule.UNLINK_MODULE));
        }
        for (int i = 0; i < 2; i++) {
            int column = left + 10 + 150 * i;
            int offset = i * NuclearFluidModule.CHANNEL_COMMANDS;
            opens[i] = button(add, "OPEN", column, top + 65, 68, () -> send.accept(offset + NuclearFluidModule.OPEN));
            closes[i] = button(add, "CLOSED", column + 73, top + 65, 71, () -> send.accept(offset + NuclearFluidModule.CLOSED));
            positions[i] = new EaSlider(column, top + 86, 144, 0, 100, 1, 100,
                value -> Component.literal("Set opening " + (int) value + "%"), value -> send.accept(offset + (int) value));
            add.accept(positions[i]);
            if (!board) {
                int channel = i;
                links[i] = button(add, "Link valve", column, top + 107, 85, () -> send.accept(NuclearFluidModule.LINK_INLET + channel));
                unlinks[i] = button(add, "Unlink", column + 89, top + 107, 55, () -> send.accept(NuclearFluidModule.UNLINK_INLET + channel));
            }
        }
    }

    private static Button button(Consumer<AbstractWidget> add, String name, int x, int y, int width, Runnable click) {
        var widget = Button.builder(Component.literal(name), ignored -> click.run()).bounds(x, y, width, 18).build();
        add.accept(widget);
        return widget;
    }

    void refresh(NuclearFluidModule.Readings data, boolean authorized, boolean manageLink, boolean linked) {
        selection(local, "Local", data.available() && !data.remote(), authorized && !board && data.available());
        selection(remote, "Remote", data.available() && data.remote(), authorized && !board && data.available());
        boolean canRun = data.available() && authorized && data.remote() == board;
        if (board) {
            links[0].active = manageLink;
            unlinks[0].active = manageLink && linked;
            local.setTooltip(Tooltip.create(Component.literal("Select Local or Remote on the linked cabinet.")));
            remote.setTooltip(Tooltip.create(Component.literal("Select Local or Remote on the linked cabinet.")));
        }
        for (int i = 0; i < 2; i++) {
            var valve = data.valve(i);
            boolean canMove = canRun && valve.adjustable();
            selection(opens[i], "OPEN", valve.available() && valve.open(), canMove);
            selection(closes[i], "CLOSED", valve.available() && !valve.open(), canMove);
            positions[i].active = canMove;
            positions[i].setFromDevice(valve.setting());
            Component reason = !data.available() ? NuclearCommandFeedback.UNAVAILABLE.text()
                : !authorized ? NuclearCommandFeedback.UNAUTHORIZED.text()
                : data.remote() != board ? (board ? NuclearCommandFeedback.FLUID_LOCAL : NuclearCommandFeedback.FLUID_REMOTE).text()
                : Component.literal(status(valve));
            opens[i].setTooltip(Tooltip.create(canMove ? Component.literal("Use the preset opening.") : reason));
            closes[i].setTooltip(Tooltip.create(canMove ? Component.literal("Close the valve and keep the preset.") : reason));
            positions[i].setTooltip(Tooltip.create(canMove ? Component.literal("Position to use when OPEN") : reason));
            if (!board) {
                links[i].active = authorized;
                unlinks[i].active = authorized && valve.status() != NuclearEquipmentLinks.Status.UNLINKED;
            }
        }
    }

    private static void selection(Button button, String label, boolean selected, boolean enabled) {
        button.active = enabled && !selected;
        button.setMessage(Component.literal(selected ? "[" + label + "]" : label));
    }

    static void labels(GuiGraphicsExtractor graphics, Font font, int top, NuclearFluidModule.Readings data) {
        for (int i = 0; i < 2; i++) {
            var valve = data.valve(i);
            int x = 10 + 150 * i;
            graphics.text(font, i == 0 ? "WATER IN" : "STEAM OUT", x, top + 21, i == 0 ? WATER : STEAM, false);
            graphics.text(font, status(valve), x, top + 32, valve.adjustable() ? GREEN : AMBER, false);
            String flow = valve.connected() ? valve.gramsPerSecond() + " g/s" : "—";
            graphics.text(font, "Measured " + flow, x, top + 43, TEXT, false);
            String requested = data.available() ? valve.requested() + "%" : "—";
            String actual = valve.available() ? valve.actual() + "%" : "—";
            graphics.text(font, "Req " + requested + "  Actual " + actual, x, top + 54, TEXT, false);
        }
    }

    static String status(NuclearFluidModule.Valve valve) {
        return switch (valve.status()) {
            case UNLINKED -> "Unlinked";
            case UNAVAILABLE -> "Equipment unavailable";
            case DISCONNECTED -> "Fluid path disconnected";
            case EXTERNAL -> "Wired signal control";
            case READY -> valve.actual() == 0 ? "Connected · Closed" : "Connected · Open";
        };
    }
}
