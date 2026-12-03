package mods.eln.nuclear;

import mods.eln.client.gui.EaSlider;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.EnumMap;
import java.util.Locale;

public final class NuclearBoardScreen extends AbstractContainerScreen<NuclearBoardMenu> {
    private enum Page { OVERVIEW, RODS, MANUAL, AUTO, SUPPLIES, ALARMS, TOTALS }
    private static final int TEXT = 0xffe8ded0;
    private static final int MUTED = 0xffb4c4c3;
    private static final int GREEN = 0xff9ed4a7;
    private static final int AMBER = 0xffeeb16e;
    private static final int RED = 0xffff8c82;
    private final EnumMap<NuclearOperatorCommand, AbstractWidget> controls = new EnumMap<>(NuclearOperatorCommand.class);
    private Page page;

    public NuclearBoardScreen(NuclearBoardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 314, 222);
        page = switch (menu.device()) {
            case RODS -> Page.RODS;
            case ALARMS, EMERGENCY -> Page.ALARMS;
            default -> Page.OVERVIEW;
        };
    }

    @Override
    protected void init() {
        super.init();
        controls.clear();
        int tab = 0;
        for (Page candidate : Page.values()) {
            var widget = addRenderableWidget(Button.builder(textKey(candidate), ignored -> {
                page = candidate;
                rebuildBoardWidgets();
            }).bounds(leftPos + 8 + tab * 43, topPos + 28, 42, 19).build());
            widget.active = candidate != page;
            tab++;
        }
        if (menu.device().board() || menu.device() == NuclearBoardContent.Device.EMERGENCY) {
            command(NuclearOperatorCommand.AZ5, 251, 193, 54);
        }
        if (menu.device().board()) {
            switch (page) {
                case OVERVIEW -> {
                    command(NuclearOperatorCommand.START, 10, 165, 54);
                    command(NuclearOperatorCommand.STOP, 68, 165, 54);
                    command(NuclearOperatorCommand.MANUAL, 126, 165, 62);
                    command(NuclearOperatorCommand.AUTOMATIC, 192, 165, 62);
                    slider(NuclearOperatorCommand.DEMAND, 10, 137, 144);
                }
                case RODS -> {
                    for (int bank = 0; bank < NuclearOperation.BANKS; bank++) {
                        slider(NuclearOperatorCommand.read(NuclearOperatorCommand.BANK_A.ordinal() + bank), 146, 70 + bank * 24, 153);
                    }
                    slider(NuclearOperatorCommand.MASTER, 146, 166, 153);
                    command(NuclearOperatorCommand.HOLD, 10, 165, 117);
                }
                case MANUAL -> {
                    slider(NuclearOperatorCommand.DEMAND, 10, 94, 144);
                    slider(NuclearOperatorCommand.LIMIT, 160, 94, 144);
                    command(NuclearOperatorCommand.TOGGLE_FUEL, 10, 124, 144);
                    command(NuclearOperatorCommand.TOGGLE_WASTE, 160, 124, 144);
                    command(NuclearOperatorCommand.MANUAL, 10, 154, 75);
                    slider(NuclearOperatorCommand.AUXILIARY, 96, 154, 155);
                }
                case AUTO -> {
                    slider(NuclearOperatorCommand.DEMAND, 10, 112, 144);
                    slider(NuclearOperatorCommand.LIMIT, 160, 112, 144);
                    command(NuclearOperatorCommand.AUTOMATIC, 10, 147, 70);
                    command(NuclearOperatorCommand.MANUAL, 85, 147, 70);
                    command(NuclearOperatorCommand.STOP, 160, 147, 70);
                }
                case ALARMS -> {
                    command(NuclearOperatorCommand.ACKNOWLEDGE, 10, 166, 85);
                    command(NuclearOperatorCommand.RESET, 99, 166, 82);
                    command(NuclearOperatorCommand.LAMP_TEST, 185, 166, 89);
                }
                default -> { }
            }
        }
        refresh();
    }

    private void rebuildBoardWidgets() {
        clearWidgets();
        init();
    }

    private void command(NuclearOperatorCommand command, int x, int y, int width) {
        Component label = commandLabel(command);
        var button = Button.builder(label, ignored -> send(command, 0))
            .bounds(leftPos + x, topPos + y, width, 20)
            .tooltip(Tooltip.create(Component.translatable("eln.nuclear.board.tip." + key(command)))).build();
        controls.put(command, addRenderableWidget(button));
    }

    private void slider(NuclearOperatorCommand command, int x, int y, int width) {
        var slider = new EaSlider(leftPos + x, topPos + y, width, 0, 100, 1, sliderValue(command, readings()),
            value -> Component.translatable("eln.nuclear.board.slider", commandLabel(command), (int) value),
            value -> send(command, (int) value));
        slider.setTooltip(Tooltip.create(Component.translatable("eln.nuclear.board.tip." + key(command))));
        controls.put(command, addRenderableWidget(slider));
    }

    private void send(NuclearOperatorCommand command, int value) {
        ClientPacketDistributor.sendToServer(new NuclearBoardMenu.Request(menu.containerId, menu.session(), command.ordinal(), value));
    }

    private static int sliderValue(NuclearOperatorCommand command, NuclearInstrumentation state) {
        return switch (command) {
            case DEMAND -> state.demand();
            case LIMIT -> state.limit();
            case AUXILIARY -> state.auxiliary();
            case BANK_A, BANK_B, BANK_C, BANK_D -> state.target(command.bank());
            case MASTER -> (state.target(0) + state.target(1) + state.target(2) + state.target(3)) / 4;
            default -> 0;
        };
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
    }

    private NuclearInstrumentation readings() {
        var panel = menu.panel();
        return panel == null ? NuclearInstrumentation.OFFLINE : panel.instruments();
    }

    private void refresh() {
        var state = readings();
        for (var entry : controls.entrySet()) {
            var command = entry.getKey();
            var widget = entry.getValue();
            boolean emergency = state.has(NuclearInstrumentation.EMERGENCY);
            widget.active = switch (command) {
                case LAMP_TEST -> menu.installer();
                case START -> menu.operator() && state.has(NuclearInstrumentation.READY);
                case RESET -> menu.operator() && state.has(NuclearInstrumentation.CAN_RESET);
                case AZ5, ACKNOWLEDGE, STOP -> menu.operator() && state.available();
                case BANK_A, BANK_B, BANK_C, BANK_D, MASTER, HOLD, AUXILIARY -> menu.operator() && !emergency
                    && state.selected() == NuclearOperation.Mode.MANUAL;
                default -> menu.operator() && state.available() && !emergency;
            };
            if (widget instanceof EaSlider slider) slider.setFromDevice(sliderValue(command, state));
            if (command == NuclearOperatorCommand.TOGGLE_FUEL || command == NuclearOperatorCommand.TOGGLE_WASTE) {
                int flag = command == NuclearOperatorCommand.TOGGLE_FUEL ? NuclearInstrumentation.FUEL_LOADING
                    : NuclearInstrumentation.WASTE_EXTRACTION;
                widget.setMessage(Component.translatable("eln.nuclear.board.toggle", commandLabel(command),
                    Component.translatable(state.has(flag) ? "eln.nuclear.board.enabled" : "eln.nuclear.board.disabled")));
            }
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        fill(graphics, 0, 0, 314, 222, 0xff171d20);
        fill(graphics, 2, 2, 312, 220, 0xff566360);
        fill(graphics, 5, 5, 309, 24, 0xff263433);
        fill(graphics, 5, 48, 309, 189, 0xff202c2c);
        fill(graphics, 5, 190, 309, 216, 0xff303d3b);
        fill(graphics, 9, 24, 305, 26, 0xffa27a50);
        for (int x : new int[]{3, 308}) {
            fill(graphics, x, 3, x + 3, 6, 0xffc4c2ad);
            fill(graphics, x, 216, x + 3, 219, 0xffc4c2ad);
        }
        if (controls.containsKey(NuclearOperatorCommand.AZ5)) {
            fill(graphics, 248, 191, 308, 215, 0xff632b2a);
        }
    }

    private void fill(GuiGraphicsExtractor g, int x, int y, int right, int bottom, int color) {
        g.fill(leftPos + x, topPos + y, leftPos + right, topPos + bottom, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var panel = menu.panel();
        var state = readings();
        draw(g, title, 10, 10, 203, TEXT);
        var link = panel == null ? NuclearPanelEntity.Link.UNAVAILABLE : panel.link();
        draw(g, link.text(), 222, 10, 81, link == NuclearPanelEntity.Link.LINKED ? GREEN : AMBER);
        if (panel != null && panel.target() != null) {
            draw(g, NuclearPanelItem.address(panel.target()), 10, 53, 195, MUTED);
            draw(g, Component.literal(panel.target().identity().toString().substring(0, 8)), 224, 53, 77, MUTED);
        }
        if (!state.available()) {
            draw(g, Component.translatable("eln.nuclear.board.unavailable"), 10, 74, 288, AMBER);
            draw(g, Component.translatable("eln.nuclear.board.bind_tip"), 10, 88, 288, MUTED);
        } else {
            switch (page) {
                case OVERVIEW -> overview(g, state);
                case RODS -> rods(g, state);
                case MANUAL -> {
                    row(g, "mode", enumKey("mode", state.selected()), 72);
                    draw(g, Component.translatable("eln.nuclear.board.manual_help"), 10, 82, 288, MUTED);
                    draw(g, Component.translatable("eln.nuclear.board.aux_signal", state.auxiliarySignal()), 10, 177, 288, MUTED);
                }
                case AUTO -> {
                    row(g, "mode", enumKey("mode", state.mode()), 70);
                    row(g, "trip", enumKey("trip", state.trip()), 83);
                    row(g, "automatic", automaticStatus(state), 96);
                    draw(g, Component.translatable("eln.nuclear.board.auto_help"), 10, 176, 288, MUTED);
                }
                case SUPPLIES -> {
                    row(g, "water", state.water() + "%", 70);
                    row(g, "coolant", state.coolant() + " g/s", 82);
                    row(g, "shell", state.temperature() + " K", 94);
                    row(g, "pressure", decimal(state.pressure()) + " bar", 106);
                    row(g, "steam", decimal(state.steam()) + " mB/s", 118);
                    row(g, "grade", state.grade(), 130);
                    row(g, "charge", state.charge(), 142);
                    row(g, "input", state.has(NuclearInstrumentation.FUEL_PRESENT) ? yes() : no(), 154);
                    row(g, "waste", state.has(NuclearInstrumentation.WASTE_ROOM) ? yes() : no(), 166);
                }
                case ALARMS -> alarms(g, state);
                case TOTALS -> {
                    row(g, "lifetime", state.totalWork(), 73);
                    row(g, "charge", state.charge(), 89);
                    row(g, "output", state.output() + "%", 105);
                    draw(g, Component.translatable("eln.nuclear.board.history_help"), 10, 130, 288, MUTED);
                }
            }
        }
        int result = menu.result();
        draw(g, Component.translatable(result > 0 ? "eln.nuclear.board.accepted" : result < 0 ? "eln.nuclear.link.action_denied"
            : menu.operator() ? "eln.nuclear.board.authorized" : "eln.nuclear.board.read_only"), 10, 200, 233, result < 0 ? RED : MUTED);
    }

    private static Component automaticStatus(NuclearInstrumentation state) {
        String key;
        if (state.has(NuclearInstrumentation.EMERGENCY)) key = "tripped";
        else if (state.mode() != NuclearOperation.Mode.AUTOMATIC) key = "idle";
        else if (100 - state.target(0) < Math.min(state.demand(), state.limit())) key = "supply_limit";
        else if (state.positions() != state.targets()) key = "positioning";
        else key = "tracking";
        return Component.translatable("eln.nuclear.board.automatic." + key);
    }

    private void overview(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        row(g, "mode", enumKey("mode", state.mode()), 69);
        row(g, "output", state.output() + "%", 81);
        row(g, "requested", state.demand() + "%", 93);
        row(g, "water", state.water() + "%", 105);
        row(g, "charge", state.charge(), 117);
        Component alarm = state.alarms() == 0 ? Component.translatable("eln.nuclear.board.no_alarms")
            : Component.translatable("eln.nuclear.board.alarm_count", Integer.bitCount(state.alarms()));
        draw(g, alarm, 163, 141, 139, state.alarms() == 0 ? GREEN : AMBER);
    }

    private void rods(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        for (int bank = 0; bank < NuclearOperation.BANKS; bank++) {
            int actual = state.position(bank);
            int y = 75 + bank * 24;
            g.fill(10, y + 9, 125, y + 12, 0xff131e21);
            g.fill(10, y + 9, 10 + actual * 115 / 100, y + 12, 0xff6fac83);
            draw(g, Component.translatable("eln.nuclear.board.rod", String.valueOf("ABCD".charAt(bank)), actual,
                Component.translatable(actual == state.target(bank) ? "eln.nuclear.board.held" : "eln.nuclear.board.moving")), 10, y, 130, TEXT);
        }
    }

    private void alarms(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        int y = 71;
        for (var alarm : NuclearOperation.Alarm.values()) {
            int bit = NuclearOperation.bit(alarm);
            if ((state.alarms() & bit) == 0) continue;
            draw(g, enumKey("alarm", alarm), 10, y, 205, (state.acknowledged() & bit) == 0 ? AMBER : MUTED);
            y += 10;
        }
        if (y == 71) draw(g, Component.translatable("eln.nuclear.board.no_alarms"), 10, y, 205, GREEN);
        row(g, "trip", enumKey("trip", state.trip()), 148);
    }

    private void row(GuiGraphicsExtractor g, String key, Object value, int y) {
        draw(g, Component.translatable("eln.nuclear.board.reading." + key, value), 10, y, 288, TEXT);
    }

    private static String decimal(int value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }
    private static Component yes() { return Component.translatable("eln.nuclear.board.available"); }
    private static Component no() { return Component.translatable("eln.nuclear.board.unavailable_short"); }
    private static String key(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    private static Component textKey(Page page) { return enumKey("page", page); }
    private static Component commandLabel(NuclearOperatorCommand command) { return enumKey("command", command); }
    private static Component enumKey(String group, Enum<?> value) {
        return Component.translatable("eln.nuclear.board." + group + "." + key(value));
    }

    private void draw(GuiGraphicsExtractor graphics, Component component, int x, int y, int width, int color) {
        String text = component.getString();
        if (font.width(text) > width) text = font.plainSubstrByWidth(text, width - font.width("…")) + "…";
        graphics.text(font, text, x, y, color, false);
    }
}
