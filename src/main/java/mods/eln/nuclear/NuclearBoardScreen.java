package mods.eln.nuclear;

import mods.eln.api.Meters;
import mods.eln.client.gui.EaSlider;
import mods.eln.nuclear.hazard.NuclearSandbox;
import mods.eln.nuclear.hazard.NuclearSandboxSequence.Stage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;

public final class NuclearBoardScreen extends AbstractContainerScreen<NuclearBoardMenu> {
    private enum Page {
        OVERVIEW(54), RODS(28), POWER(34), FUEL(25), FLUIDS(34), ALARMS(38), HAZARDS(45), HISTORY(40);

        final int width;

        Page(int width) { this.width = width; }
    }

    private enum FluidPage { CIRCUIT, MODULE, EQUIPMENT }

    private static final int WIDTH = 314, HEIGHT = 222;
    private static final int TEXT = 0xffedf4ed, MUTED = 0xffaabcb9, ACCENT = 0xff91e1d1;
    private static final int GREEN = 0xff9bdfa6, AMBER = 0xffffca82, RED = 0xffffa298, BLUE = 0xff9bd2ff;
    private static final int FRAME = 0xff57706d, DARK = 0xff111a1d, PANEL = 0xff253638, LINE = 0xff3c5353;
    private static final int BODY_TOP = 55, FOOTER_TOP = 193;
    private static final String BOARD = "eln.nuclear.board.";

    private final EnumMap<NuclearOperatorCommand, AbstractWidget> controls = new EnumMap<>(NuclearOperatorCommand.class);
    private final EnumMap<Page, ConsoleButton> tabs = new EnumMap<>(Page.class);
    private final List<AbstractWidget> pageControls = new ArrayList<>();
    private Page page;
    private FluidPage fluidPage = FluidPage.CIRCUIT;
    private NuclearFluidControls fluidControls;
    private ConsoleButton sandboxOverdrive;
    private EaSlider sandboxIntensity;
    private NuclearEquipmentLinks.Role equipmentRole = NuclearEquipmentLinks.Role.INLET;
    private ConsoleButton linkEquipment, unlinkEquipment, automaticEquipment, lessEquipment, moreEquipment;
    private EaSlider equipmentSetting;

    public NuclearBoardScreen(NuclearBoardMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, WIDTH, HEIGHT);
        page = switch (menu.device()) {
            case RODS -> Page.RODS;
            case ALARMS, EMERGENCY -> Page.ALARMS;
            case POWER -> Page.POWER;
            default -> Page.OVERVIEW;
        };
    }

    @Override
    protected void init() {
        super.init();
        controls.clear();
        tabs.clear();
        pageControls.clear();
        fluidControls = null;
        sandboxOverdrive = null;
        sandboxIntensity = null;
        equipmentSetting = null;
        if (menu.device().board()) {
            int x = 5;
            for (Page candidate : Page.values()) {
                var name = enumKey("page", candidate);
                var tab = button(name, x, 33, candidate.width, 18, () -> {
                    page = candidate;
                    rebuildBoardWidgets();
                });
                tab.setTooltip(Tooltip.create(name));
                tab.navigation = true;
                tab.select(page == candidate);
                tabs.put(candidate, tab);
                x += candidate.width + 1;
            }
            pageWidgets();
        }
        if (menu.device().board() || menu.device() == NuclearBoardContent.Device.EMERGENCY)
            command(NuclearOperatorCommand.AZ5, 250, 196, 54);
        refresh();
    }

    private void pageWidgets() {
        switch (page) {
            case OVERVIEW -> {
                command(NuclearOperatorCommand.START, 10, 170, 69);
                command(NuclearOperatorCommand.STOP, 84, 170, 69);
                command(NuclearOperatorCommand.MANUAL, 158, 170, 71);
                command(NuclearOperatorCommand.AUTOMATIC, 234, 170, 70);
            }
            case POWER -> {
                slider(NuclearOperatorCommand.DEMAND, 10, 173, 144);
                slider(NuclearOperatorCommand.LIMIT, 160, 173, 144);
            }
            case RODS -> {
                for (int bank = 0; bank < NuclearOperation.BANKS; bank++) {
                    slider(NuclearOperatorCommand.read(NuclearOperatorCommand.BANK_A.ordinal() + bank),
                        153, 69 + bank * 21, 151);
                }
                slider(NuclearOperatorCommand.MASTER, 10, 155, 144);
                slider(NuclearOperatorCommand.AUXILIARY, 160, 155, 144);
                command(NuclearOperatorCommand.HOLD, 10, 175, 144);
                sandboxButton(160, 175, 144);
            }
            case FUEL -> {
                command(NuclearOperatorCommand.TOGGLE_REFUEL, 10, 147, 94);
                command(NuclearOperatorCommand.TOGGLE_FUEL, 110, 147, 94);
                command(NuclearOperatorCommand.TOGGLE_WASTE, 210, 147, 94);
                command(NuclearOperatorCommand.LOAD_ASSEMBLY, 10, 169, 144);
                command(NuclearOperatorCommand.TAKE_SPENT, 160, 169, 144);
            }
            case FLUIDS -> {
                for (var candidate : FluidPage.values()) {
                    button(ui("fluid." + key(candidate)), 10 + candidate.ordinal() * 99, 56, 96, 17, () -> {
                        fluidPage = candidate;
                        rebuildBoardWidgets();
                    }).select(fluidPage == candidate);
                }
                if (fluidPage == FluidPage.MODULE)
                    fluidControls = new NuclearFluidControls(leftPos, topPos + 75, true, this::addPageWidget,
                        value -> send(NuclearOperatorCommand.FLUID_ACTION, value));
                else if (fluidPage == FluidPage.EQUIPMENT) equipmentWidgets();
            }
            case ALARMS -> {
                command(NuclearOperatorCommand.ACKNOWLEDGE, 10, 170, 94);
                command(NuclearOperatorCommand.RESET, 110, 170, 94);
                command(NuclearOperatorCommand.LAMP_TEST, 210, 170, 94);
            }
            case HAZARDS -> {
                sandboxButton(10, 169, 144);
                sandboxIntensity = addPageWidget(new EaSlider(leftPos + 160, topPos + 169, 144, 0, 100, 1,
                    readings().sandboxIntensity(), value -> ui("intensity", (int) value),
                    value -> send(NuclearOperatorCommand.SANDBOX_INTENSITY, (int) value)));
            }
            case HISTORY -> { }
        }
    }

    private <T extends AbstractWidget> T addPageWidget(T widget) {
        pageControls.add(widget);
        return addRenderableWidget(widget);
    }

    private void rebuildBoardWidgets() {
        clearWidgets();
        init();
    }

    private ConsoleButton button(Component label, int x, int y, int width, int height, Runnable click) {
        var widget = new ConsoleButton(label, x, y, width, height, click);
        return addRenderableWidget(widget);
    }

    private ConsoleButton pageButton(Component label, int x, int y, int width, int height, Runnable click) {
        var widget = button(label, x, y, width, height, click);
        pageControls.add(widget);
        return widget;
    }

    private void command(NuclearOperatorCommand command, int x, int y, int width) {
        var widget = button(commandLabel(command), x, y, width, 18, () -> send(command, 0));
        controls.put(command, widget);
        if (command == NuclearOperatorCommand.AZ5) widget.emergency = true;
        else pageControls.add(widget);
    }

    private void sandboxButton(int x, int y, int width) {
        sandboxOverdrive = pageButton(ui("overdrive"), x, y, width, 18,
            () -> send(NuclearOperatorCommand.SANDBOX_INTENSITY, readings().sandboxIntensity() == 0 ? 25 : 0));
    }

    private void equipmentWidgets() {
        for (var role : NuclearEquipmentLinks.Role.values()) {
            pageButton(equipmentText(role.key()), 10 + role.ordinal() * 59, 78, 58, 17, () -> {
                equipmentRole = role;
                rebuildBoardWidgets();
            }).select(role == equipmentRole);
        }
        int role = equipmentRole.ordinal();
        equipmentSetting = addPageWidget(new EaSlider(leftPos + 42, topPos + 139, 229, 0, 100, 1,
            equipmentReading(equipmentRole).requested(), value -> hasEquipmentReading(equipmentReading(equipmentRole))
                ? equipmentText("request", (int) value) : ui("command_unmeasured"),
            value -> send(NuclearOperatorCommand.EQUIPMENT_SET, role * 101 + (int) value)));
        lessEquipment = pageButton(equipmentText("less"), 10, 139, 30, 20, () -> adjustEquipment(-5));
        moreEquipment = pageButton(equipmentText("more"), 273, 139, 31, 20, () -> adjustEquipment(5));
        linkEquipment = pageButton(equipmentText("link"), 10, 166, 81, 19, () -> send(NuclearOperatorCommand.EQUIPMENT_LINK, role));
        unlinkEquipment = pageButton(equipmentText("unlink"), 94, 166, 81, 19, () -> send(NuclearOperatorCommand.EQUIPMENT_UNLINK, role));
        automaticEquipment = pageButton(equipmentText("auto"), 178, 166, 126, 19, () -> send(NuclearOperatorCommand.EQUIPMENT_AUTO, role));
    }

    private NuclearEquipmentLinks.Reading equipmentReading(NuclearEquipmentLinks.Role role) {
        var panel = menu.panel();
        return panel == null ? NuclearEquipmentLinks.Reading.UNLINKED : panel.equipmentReadings().get(role.ordinal());
    }

    private void adjustEquipment(int delta) {
        var reading = equipmentReading(equipmentRole);
        int target = reading.switchOnly() ? delta < 0 ? 0 : 100 : Math.clamp(reading.requested() + delta, 0, 100);
        send(NuclearOperatorCommand.EQUIPMENT_SET, equipmentRole.ordinal() * 101 + target);
    }

    private void slider(NuclearOperatorCommand command, int x, int y, int width) {
        var widget = new EaSlider(leftPos + x, topPos + y, width, 18, false, 0, 100, 1, sliderValue(command, readings()),
            value -> label("slider", commandLabel(command), (int) value), value -> send(command, (int) value));
        controls.put(command, addPageWidget(widget));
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
        boolean emergency = state.has(NuclearInstrumentation.EMERGENCY);
        for (var widget : pageControls) widget.visible = state.available();
        for (var entry : controls.entrySet()) {
            var command = entry.getKey();
            var widget = entry.getValue();
            var mode = switch (command) {
                case MANUAL -> NuclearOperation.Mode.MANUAL;
                case AUTOMATIC -> NuclearOperation.Mode.AUTOMATIC;
                default -> null;
            };
            boolean selectedMode = state.available() && mode == state.selected();
            widget.active = switch (command) {
                case LAMP_TEST -> menu.installer();
                case START -> menu.operator() && state.has(NuclearInstrumentation.READY);
                case RESET -> menu.operator() && state.has(NuclearInstrumentation.CAN_RESET);
                case MANUAL, AUTOMATIC -> menu.operator() && state.available() && !state.failed() && !selectedMode
                    && NuclearOperation.allowsModeChange(mode, emergency, state.trip(), state.has(NuclearInstrumentation.SANDBOX_ENABLED));
                case AZ5, ACKNOWLEDGE, STOP, LOAD_ASSEMBLY, TAKE_SPENT -> menu.operator() && state.available();
                case BANK_A, BANK_B, BANK_C, BANK_D, MASTER, HOLD, AUXILIARY -> menu.operator() && state.available()
                    && !emergency && !state.failed() && state.selected() == NuclearOperation.Mode.MANUAL;
                case DEMAND -> menu.operator() && state.available() && !emergency && !state.failed()
                    && state.selected() == NuclearOperation.Mode.AUTOMATIC;
                default -> menu.operator() && state.available() && !emergency && !state.failed();
            };
            if (command == NuclearOperatorCommand.LAMP_TEST) widget.visible = true;
            if (mode != null && widget instanceof ConsoleButton button) {
                button.selected = selectedMode;
                widget.setMessage(selectedMode ? label("selected", commandLabel(command)) : commandLabel(command));
            }
            if (widget instanceof EaSlider slider) slider.setFromDevice(sliderValue(command, state));
            widget.setTooltip(Tooltip.create(commandHint(command, state, widget.active, selectedMode)));
            int flag = switch (command) {
                case TOGGLE_FUEL -> NuclearInstrumentation.FUEL_LOADING;
                case TOGGLE_WASTE -> NuclearInstrumentation.WASTE_EXTRACTION;
                case TOGGLE_REFUEL -> NuclearInstrumentation.AUTO_REFUEL;
                default -> 0;
            };
            if (flag != 0)
                widget.setMessage(label("toggle", commandLabel(command), enabled(state.has(flag))));
        }

        var hazardTab = tabs.get(Page.HAZARDS);
        if (hazardTab != null) hazardTab.warning = state.sandboxIntensity() > 0 || state.sandboxProgress() > 0;
        refreshSandbox(state);
        var panel = menu.panel();
        if (fluidControls != null)
            fluidControls.refresh(panel == null ? NuclearFluidModule.Readings.OFFLINE : panel.fluidReadings(),
                menu.fluidOperator(), menu.operator() && menu.installer(), panel != null && panel.hasFluidModule());
        if (equipmentSetting != null) refreshEquipment(state);
    }

    private Component commandHint(NuclearOperatorCommand command, NuclearInstrumentation state, boolean active, boolean selectedMode) {
        if (active) return label("tip." + key(command));
        if (selectedMode) return ui("selected_mode");
        if (!state.available()) return NuclearCommandFeedback.UNAVAILABLE.text();
        if (!menu.operator() || command == NuclearOperatorCommand.LAMP_TEST) return NuclearCommandFeedback.UNAUTHORIZED.text();
        if (command == NuclearOperatorCommand.START) return startHint(state);
        if (command == NuclearOperatorCommand.RESET) return resetSummary(state);
        if (state.failed()) return NuclearCommandFeedback.FAILED.text();
        if (state.has(NuclearInstrumentation.EMERGENCY)) return NuclearCommandFeedback.EMERGENCY.text();
        return command == NuclearOperatorCommand.DEMAND ? ui("auto_only") : NuclearCommandFeedback.MANUAL.text();
    }

    private void refreshSandbox(NuclearInstrumentation state) {
        if (sandboxOverdrive == null) return;
        boolean armed = state.sandboxIntensity() > 0;
        boolean canAdjust = menu.operator() && state.available() && !state.failed() && (state.sandboxEffects() & 4) != 0;
        sandboxOverdrive.visible = state.available()
            && (page == Page.HAZARDS || state.has(NuclearInstrumentation.SANDBOX_ENABLED) || state.sandboxProgress() > 0);
        sandboxOverdrive.active = canAdjust && (armed ? state.sandboxProgress() < 85 : state.manualSandbox());
        sandboxOverdrive.warning = armed;
        sandboxOverdrive.setMessage(ui(armed ? "disarm" : "overdrive"));
        var reason = menu.operator() ? sandboxStatus(state) : NuclearCommandFeedback.UNAUTHORIZED.text();
        sandboxOverdrive.setTooltip(Tooltip.create(reason));
        if (sandboxIntensity != null) {
            sandboxIntensity.active = canAdjust && (armed || state.manualSandbox()) && state.sandboxProgress() > 0;
            sandboxIntensity.setFromDevice(state.sandboxIntensity());
            sandboxIntensity.setTooltip(Tooltip.create(sandboxIntensity.active ? ui("intensity_tip") : reason));
        }
    }

    private void refreshEquipment(NuclearInstrumentation state) {
        var reading = equipmentReading(equipmentRole);
        boolean adjustable = menu.operator() && reading.status() == NuclearEquipmentLinks.Status.READY;
        equipmentSetting.active = adjustable && !reading.switchOnly();
        equipmentSetting.setFromDevice(reading.requested());
        lessEquipment.active = adjustable && reading.requested() > 0;
        moreEquipment.active = adjustable && reading.requested() < 100;
        automaticEquipment.active = adjustable && !reading.automatic() && !state.manualSandbox();
        automaticEquipment.selected = reading.automatic() && !state.manualSandbox();
        linkEquipment.active = menu.installer() && menu.operator();
        unlinkEquipment.active = linkEquipment.active && reading.status() != NuclearEquipmentLinks.Status.UNLINKED;
        var reason = menu.operator() ? equipmentText(key(reading.status())) : NuclearCommandFeedback.UNAUTHORIZED.text();
        equipmentSetting.setTooltip(Tooltip.create(adjustable && reading.switchOnly() ? ui("switch_only") : reason));
        automaticEquipment.setTooltip(Tooltip.create(state.manualSandbox() ? NuclearCommandFeedback.MANUAL_SANDBOX.text() : reason));
        linkEquipment.setTooltip(Tooltip.create(linkEquipment.active
            ? equipmentText("pair", equipmentText(equipmentRole.key())) : NuclearCommandFeedback.UNAUTHORIZED.text()));
        unlinkEquipment.setTooltip(Tooltip.create(!linkEquipment.active ? NuclearCommandFeedback.UNAUTHORIZED.text() : reason));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        g.fill(leftPos, topPos, leftPos + WIDTH, topPos + HEIGHT, DARK);
        g.fill(leftPos + 1, topPos + 1, leftPos + WIDTH - 1, topPos + HEIGHT - 1, FRAME);
        g.fill(leftPos + 3, topPos + 3, leftPos + WIDTH - 3, topPos + HEIGHT - 3, DARK);
        g.fill(leftPos + 4, topPos + 4, leftPos + WIDTH - 4, topPos + 31, PANEL);
        g.fill(leftPos + 4, topPos + FOOTER_TOP, leftPos + WIDTH - 4, topPos + 218, PANEL);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        var panel = menu.panel();
        var state = readings();
        Component heading = menu.device().board() ? ui("title") : title;
        text(g, heading, 10, 8, menu.device().board() ? 148 : 189, TEXT);
        var link = panel == null ? NuclearPanelEntity.Link.UNAVAILABLE : panel.link();
        Component address = link == NuclearPanelEntity.Link.LINKED && panel.target() != null
            ? Component.translatable("eln.nuclear.link.coordinates", panel.target().position().getX(),
                panel.target().position().getY(), panel.target().position().getZ())
            : link.text();
        text(g, address, 10, 20, 200, state.available() ? ACCENT : AMBER);
        if (state.available())
            right(g, plantState(state), 304, 8, menu.device().board() ? 149 : 105, stateColor(state));
        boolean operator = menu.operator() && (menu.device().board() || menu.device() == NuclearBoardContent.Device.EMERGENCY);
        right(g, ui(operator ? "operator" : "observer"), 304, 20, 89, operator ? ACCENT : MUTED);
        if (!state.available()) offline(g, panel);
        else switch (page) {
            case OVERVIEW -> overview(g, state);
            case RODS -> rods(g, state);
            case POWER -> power(g, state, mouseX, mouseY);
            case FUEL -> fuel(g, state);
            case FLUIDS -> fluids(g, state);
            case ALARMS -> alarms(g, state);
            case HAZARDS -> hazards(g, state);
            case HISTORY -> history(g, state, mouseX, mouseY);
        }
        var emergency = state.has(NuclearInstrumentation.EMERGENCY);
        Component feedback = menu.result() != 0 ? menu.feedback() : emergency
            ? ui("latched") : ui(operator ? "authorized" : "view_only");
        int feedbackColor = menu.result() < 0 || emergency ? RED : MUTED;
        if (font.width(feedback) <= 232) text(g, feedback, 11, 201, 232, feedbackColor);
        else wrapped(g, feedback, 11, 197, 232, feedbackColor);
    }

    private void offline(GuiGraphicsExtractor g, NuclearBoardEntity panel) {
        g.fill(10, 80, 304, 143, PANEL);
        g.fill(10, 80, 12, 143, AMBER);
        wrapped(g, label("unavailable"), 18, 88, 276, AMBER);
        if (panel != null && panel.target() != null)
            text(g, NuclearPanelItem.address(panel.target()), 18, 108, 276, TEXT);
        wrapped(g, label("bind_tip"), 18, 121, 276, MUTED);
    }

    private static Component plantState(NuclearInstrumentation state) {
        if (state.failed()) return ui("failed");
        if (state.has(NuclearInstrumentation.EMERGENCY))
            return ui(state.trip() == NuclearOperation.Trip.EMERGENCY_BUTTON ? "latched" : "tripped");
        return running(state) ? ui("running", selectedMode(state)) : enumKey("mode", state.mode());
    }

    private static int stateColor(NuclearInstrumentation state) {
        if (state.failed() || state.has(NuclearInstrumentation.EMERGENCY) || state.mode() == NuclearOperation.Mode.FAULTED) return RED;
        return running(state) ? GREEN : AMBER;
    }

    private static boolean running(NuclearInstrumentation state) {
        return state.mode() == NuclearOperation.Mode.MANUAL || state.mode() == NuclearOperation.Mode.AUTOMATIC;
    }

    private static Component selectedMode(NuclearInstrumentation state) {
        return state.selected() == NuclearOperation.Mode.MANUAL
            ? state.manualSandbox() ? ui("manual_sandbox") : commandLabel(NuclearOperatorCommand.MANUAL)
            : commandLabel(NuclearOperatorCommand.AUTOMATIC);
    }

    private void overview(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var output = state.generation();
        metric(g, 0, BODY_TOP, "heat", watts(output.actualThermal()), AMBER);
        metric(g, 1, BODY_TOP, "turbine", electrical(output), ACCENT);
        metric(g, 2, BODY_TOP, "active_fuel", state.charge() > 0 ? grade(state.grade()) : ui("no_charge"), TEXT);
        boolean waterLinked = state.diagnostics().inletConnected();
        boolean steamLinked = state.diagnostics().outletConnected();
        boolean fuelBlocked = !state.has(NuclearInstrumentation.FUEL_LOADING) && state.fuel().fresh() > 0;
        boolean spentRoom = state.has(NuclearInstrumentation.WASTE_ROOM) && !state.fuel().pending();
        boolean sandbox = state.has(NuclearInstrumentation.SANDBOX_ENABLED);
        boolean sandboxActive = state.sandboxIntensity() > 0 || state.sandboxProgress() > 0;
        status(g, 10, 87, "water", ui(!waterLinked ? "disconnected" : state.has(NuclearInstrumentation.WATER_READY) ? "water_ok" : "water_low", state.water()),
            waterLinked && state.has(NuclearInstrumentation.WATER_READY) ? BLUE : AMBER);
        status(g, 160, 87, "steam", ui(!steamLinked ? "disconnected" : state.has(NuclearInstrumentation.STEAM_FLOWING) ? "flowing" : "no_flow"),
            steamLinked ? TEXT : AMBER);
        status(g, 10, 100, "fuel", ui(fuelBlocked ? "feed_closed" : state.fuel().fresh() == 0 ? "empty" : "queued", state.fuel().fresh()),
            state.charge() > 0 || state.has(NuclearInstrumentation.FUEL_PRESENT) ? TEXT : AMBER);
        status(g, 160, 100, "spent", ui(spentRoom ? "space_ready" : "full"), spentRoom ? TEXT : AMBER);
        status(g, 10, 113, "alarms", ui(state.alarms() == 0 ? "clear" : "alarm_count", Integer.bitCount(state.alarms())),
            state.alarms() == 0 ? GREEN : AMBER);
        status(g, 160, 113, "sandbox", ui(!sandbox ? "off" : sandboxActive ? "event_active" : "on"),
            sandboxActive ? RED : sandbox ? AMBER : MUTED);
        status(g, 10, 126, "mode", selectedMode(state), state.manualSandbox() ? AMBER : ACCENT);
        status(g, 160, 126, "reset", ui(state.has(NuclearInstrumentation.CAN_RESET) ? "eligible"
            : hasResetBlock(state, NuclearDiagnostics.ResetBlock.NO_FAULT) ? "no_fault" : "blocked"),
            state.has(NuclearInstrumentation.CAN_RESET) ? GREEN : MUTED);
        line(g, "last_stop", enumKey("trip", state.trip()), 141, state.has(NuclearInstrumentation.EMERGENCY) ? RED : TEXT);
        int limitCount = Integer.bitCount(output.limits());
        boolean ready = state.has(NuclearInstrumentation.READY);
        Component next = state.has(NuclearInstrumentation.CAN_RESET) ? ui("reset_before_start") : running(state)
            ? ui(limitCount == 0 ? "no_limits" : "see_limits", limitCount) : startHint(state);
        line(g, "status", next, 154, ready || running(state) && limitCount == 0 ? GREEN : AMBER);
    }

    private static Component startHint(NuclearInstrumentation state) {
        if (state.failed()) return NuclearCommandFeedback.FAILED.text();
        if (state.has(NuclearInstrumentation.EMERGENCY)) return NuclearCommandFeedback.EMERGENCY.text();
        return switch (state.mode()) {
            case MANUAL, AUTOMATIC -> ui("running_short");
            case WAITING_FOR_FUEL, WAITING_FOR_OUTPUT, WAITING_FOR_WATER -> enumKey("mode", state.mode());
            default -> {
                if (state.has(NuclearInstrumentation.READY)) yield label("start_available");
                if (hasResetBlock(state, NuclearDiagnostics.ResetBlock.RESIDUAL) || hasResetBlock(state, NuclearDiagnostics.ResetBlock.HOT))
                    yield NuclearCommandFeedback.COOLDOWN.text();
                if (!state.manualSandbox() && !state.has(NuclearInstrumentation.WATER_READY)) yield NuclearCommandFeedback.WATER.text();
                if (!state.has(NuclearInstrumentation.WASTE_ROOM) || state.fuel().pending()) yield NuclearCommandFeedback.SPENT.text();
                if (!state.has(NuclearInstrumentation.FUEL_PRESENT) && state.charge() == 0) yield NuclearCommandFeedback.FUEL.text();
                yield label("start_blocked");
            }
        };
    }

    private void power(GuiGraphicsExtractor g, NuclearInstrumentation state, int mouseX, int mouseY) {
        var output = state.generation();
        metric(g, 0, BODY_TOP, "heat_request", watts(output.requestedThermal()), AMBER);
        metric(g, 1, BODY_TOP, "heat", watts(output.actualThermal()), AMBER);
        metric(g, 2, BODY_TOP, "heat_rating", watts(output.ratedThermal()), TEXT);
        metric(g, 0, 84, "turbine", electrical(output), ACCENT);
        metric(g, 1, 84, "net", output.netAvailable() ? watts(output.net()) : Component.literal("—"), ACCENT);
        var load = equipmentReading(NuclearEquipmentLinks.Role.LOAD);
        metric(g, 2, 84, "load_meter", hasEquipmentReading(load) ? watts(load.watts()) : Component.literal("—"), ACCENT);
        if (output.electric() < 0 && isHovering(10, 84, 96, 26, mouseX, mouseY))
            g.setTooltipForNextFrame(ui("turbine_unmeasured"), mouseX, mouseY);
        if (!output.netAvailable() && isHovering(109, 84, 96, 26, mouseX, mouseY))
            g.setTooltipForNextFrame(ui("net_unmeasured"), mouseX, mouseY);
        if (!hasEquipmentReading(load) && isHovering(208, 84, 96, 26, mouseX, mouseY))
            g.setTooltipForNextFrame(ui("load_unmeasured"), mouseX, mouseY);
        text(g, ui("limits"), 10, 115, 137, TEXT);
        right(g, state.selected() == NuclearOperation.Mode.MANUAL ? ui("rods_set_request") : automaticStatus(state),
            304, 115, 158, MUTED);
        int index = 0;
        for (var limit : NuclearGeneration.Limit.values()) {
            if ((output.limits() & limit.bit()) == 0) continue;
            text(g, ui("limit." + key(limit)), 10 + index % 4 * 75, 126 + index / 4 * 9, 72, AMBER);
            index++;
        }
        if (index == 0) text(g, label("no_limits"), 10, 128, 292, GREEN);
        if (menu.device().board()) {
            text(g, ui("demand_setting"), 10, 162, 144, MUTED);
            text(g, ui("ceiling_setting"), 160, 162, 144, MUTED);
        }
    }

    private static Component automaticStatus(NuclearInstrumentation state) {
        String key;
        if (state.has(NuclearInstrumentation.EMERGENCY)) key = "tripped";
        else if (state.mode() != NuclearOperation.Mode.AUTOMATIC) key = "idle";
        else if (state.diagnostics().autoLimit() != NuclearOperation.AutoLimit.NONE) key = key(state.diagnostics().autoLimit());
        else if (state.demand() == 0 || state.limit() == 0) key = "zero_demand";
        else if (state.positions() != state.targets()) key = "positioning";
        else key = "tracking";
        return label("automatic." + key);
    }

    private void rods(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        text(g, ui("insertion_help"), 10, 56, 199, MUTED);
        right(g, ui("aux_signal", state.auxiliarySignal()), 304, 56, 96, MUTED);
        for (int bank = 0; bank < NuclearOperation.BANKS; bank++) {
            int actual = state.position(bank);
            int target = state.target(bank);
            int y = 69 + bank * 21;
            g.fill(10, y, 147, y + 18, PANEL);
            text(g, Component.literal(String.valueOf("ABCD".charAt(bank))), 14, y + 4, 11, TEXT);
            text(g, ui("rod_actual", actual), 30, y + 2, 54, ACCENT);
            text(g, ui("rod_target", target), 89, y + 2, 57, AMBER);
            g.fill(30, y + 12, 141, y + 15, DARK);
            g.fill(30, y + 12, 30 + actual * 110 / 100, y + 15, ACCENT);
            int mark = 30 + target * 110 / 100;
            g.fill(mark, y + 11, mark + 1, y + 16, AMBER);
        }
        if (!menu.device().board()) text(g, ui("view_only"), 10, 159, 292, MUTED);
    }

    private void fuel(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var fuel = state.fuel();
        metric(g, 0, BODY_TOP, "active_fuel", state.charge() > 0 ? grade(state.grade()) : ui("no_charge"), TEXT);
        metric(g, 1, BODY_TOP, "fuel_remaining", state.charge() > 0
            ? Component.literal(String.format(Locale.ROOT, "%.1f%%", 100 * fuel.remainingFraction(state.charge())))
            : Component.literal("—"), ACCENT);
        metric(g, 2, BODY_TOP, "refueling", refuelState(state), state.has(NuclearInstrumentation.AUTO_REFUEL) ? ACCENT : MUTED);
        reading(g, 10, 86, "assembly_runtime", runtime(fuel.assemblySeconds()));
        reading(g, 160, 86, "supply_runtime", runtime(fuel.supplySeconds()));
        reading(g, 10, 98, "fresh", fuel.fresh());
        reading(g, 160, 98, "spent_count", fuel.spent() + " / " + fuel.spentCapacity() + (fuel.pending() ? " (+1)" : ""));
        reading(g, 10, 110, "consumption", String.format(Locale.ROOT, "%.1f work/s", state.work() / 5.0));
        reading(g, 160, 110, "cycles", fuel.cycles());
        line(g, "last_refuel", fuel.lastGrade() == 0 ? ui("none") : label("refuel_event", fuel.lastGrade(), fuel.lastTick()), 122, TEXT);
        line(g, "fuel_detail", state.charge() > 0 ? ui("paid_work", state.charge())
            : state.grade() > 0 ? ui("next_grade", state.grade()) : ui("no_charge"), 134, MUTED);
    }

    private static Component refuelState(NuclearInstrumentation state) {
        return switch (state.mode()) {
            case WAITING_FOR_FUEL -> ui("wait_fuel");
            case WAITING_FOR_OUTPUT -> ui("wait_spent");
            case WAITING_FOR_WATER -> ui("wait_water");
            default -> !state.has(NuclearInstrumentation.AUTO_REFUEL) ? ui("off")
                : state.has(NuclearInstrumentation.OPERATING_PERMISSION) ? ui("armed") : ui("ready_on_start");
        };
    }

    private void fluids(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var panel = menu.panel();
        if (panel == null) return;
        switch (fluidPage) {
            case CIRCUIT -> {
                g.fill(10, 80, 154, 151, PANEL);
                g.fill(160, 80, 304, 151, PANEL);
                text(g, ui("water_in"), 15, 84, 134, BLUE);
                text(g, ui("steam_out"), 165, 84, 134, AMBER);
                text(g, connection(state.diagnostics().inletConnected()), 15, 96, 134, TEXT);
                text(g, connection(state.diagnostics().outletConnected()), 165, 96, 134, TEXT);
                reading(g, 15, 107, "water_minimum", state.water() + "% / " + state.diagnostics().minimumWater() + "%");
                reading(g, 15, 119, "coolant", state.coolant() + " g/s");
                reading(g, 15, 131, "shell", state.temperature() + " K");
                reading(g, 165, 107, "steam", decimal(state.steam()) + " mB/s");
                reading(g, 165, 119, "pressure", decimal(state.pressure()) + " bar");
                reading(g, 165, 131, "source_pressure", decimal(state.generation().sourcePressure()) + " bar");
                line(g, "module", moduleStatus(panel), 159, panel.fluidReadings().available() ? ACCENT : AMBER);
            }
            case MODULE -> {
                NuclearFluidControls.labels(g, font, 75, panel.fluidReadings());
                text(g, moduleStatus(panel), 10, 183, 294, panel.fluidReadings().available() && menu.fluidOperator() ? ACCENT : AMBER);
            }
            case EQUIPMENT -> equipment(g, state);
        }
    }

    private Component moduleStatus(NuclearBoardEntity panel) {
        var fluid = panel.fluidReadings();
        return ui(!panel.hasFluidModule() ? "module_unlinked" : !fluid.available() ? "module_unavailable"
            : !fluid.remote() ? "module_local" : menu.fluidOperator() ? "module_remote" : "module_observer");
    }

    private void equipment(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var reading = equipmentReading(equipmentRole);
        text(g, equipmentText(key(reading.status())), 10, 101, 294,
            reading.status() == NuclearEquipmentLinks.Status.READY ? ACCENT : AMBER);
        if (hasEquipmentReading(reading)) {
            reading(g, 10, 113, equipmentRole == NuclearEquipmentLinks.Role.LOAD ? "equipment_load" : "equipment_actual",
                reading.actual() + "%");
            if (equipmentRole != NuclearEquipmentLinks.Role.INLET && equipmentRole != NuclearEquipmentLinks.Role.OUTLET)
                reading(g, 160, 113, "equipment_power", Meters.watts(reading.watts()));
            String mode = reading.automatic() ? state.manualSandbox() ? "auto_paused" : "auto_mode" : "manual_mode";
            text(g, equipmentText(mode), 10, 125, 294, MUTED);
        }
    }

    private static boolean hasEquipmentReading(NuclearEquipmentLinks.Reading reading) {
        return reading.status() == NuclearEquipmentLinks.Status.READY || reading.status() == NuclearEquipmentLinks.Status.EXTERNAL;
    }

    private void alarms(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        text(g, label("active_alarms"), 10, 57, 144, TEXT);
        text(g, resetSummary(state), 160, 57, 144, state.has(NuclearInstrumentation.CAN_RESET) ? GREEN : AMBER);
        rule(g, 69);
        int y = 75;
        for (var alarm : NuclearOperation.Alarm.values()) {
            int bit = NuclearOperation.bit(alarm);
            if ((state.alarms() & bit) == 0) continue;
            var name = alarm == NuclearOperation.Alarm.LOW_WATER && state.manualSandbox() ? label("low_water_warning") : enumKey("alarm", alarm);
            boolean acknowledged = (state.acknowledged() & bit) != 0;
            var severity = alarm == NuclearOperation.Alarm.EMERGENCY || alarm == NuclearOperation.Alarm.FAULT || alarm == NuclearOperation.Alarm.CRITICAL;
            text(g, acknowledged ? label("selected", name) : name, 10, y, 144, acknowledged ? MUTED : severity ? RED : AMBER);
            y += 10;
        }
        if (y == 75) text(g, label("no_alarms"), 10, 75, 144, GREEN);
        text(g, ui("last_stop"), 10, 144, 144, MUTED);
        text(g, enumKey("trip", state.trip()), 10, 155, 144, state.has(NuclearInstrumentation.EMERGENCY) ? RED : TEXT);
        y = 75;
        var diagnostics = state.diagnostics();
        for (var block : NuclearDiagnostics.ResetBlock.values()) {
            if ((diagnostics.resetBlocks() & block.bit()) == 0) continue;
            Component reason = switch (block) {
                case RESIDUAL -> block.text().copy().append(" · " + time(diagnostics.residualTicks()));
                case HOLD -> block.text().copy().append(" · " + time(diagnostics.holdTicks()));
                case HOT -> block.text().copy().append(" · " + state.temperature() + " K");
                case LOW_WATER -> block.text().copy().append(" · " + state.water() + "%");
                default -> block.text();
            };
            text(g, reason, 160, y, 144, MUTED);
            y += 10;
        }
    }

    private Component resetSummary(NuclearInstrumentation state) {
        if (!menu.operator()) return ui("reset_operator");
        if (state.has(NuclearInstrumentation.CAN_RESET)) return label("reset.ready");
        return hasResetBlock(state, NuclearDiagnostics.ResetBlock.NO_FAULT) ? ui("reset_no_fault") : label("reset.blocked");
    }

    private static boolean hasResetBlock(NuclearInstrumentation state, NuclearDiagnostics.ResetBlock block) {
        return (state.diagnostics().resetBlocks() & block.bit()) != 0;
    }

    private Component sandboxStatus(NuclearInstrumentation state) {
        if (!state.available()) return NuclearCommandFeedback.UNAVAILABLE.text();
        if (!state.has(NuclearInstrumentation.SANDBOX_ENABLED)) return ui("sandbox_disabled");
        if ((state.sandboxEffects() & 4) == 0) return ui("instability_disabled");
        if (state.failed()) return NuclearCommandFeedback.FAILED.text();
        if (state.sandboxStage().ordinal() >= Stage.MELTDOWN.ordinal()) return ui("meltdown_committed");
        if ((state.sandboxEffects() & 8) == 0 && state.sandboxProgress() >= 84) return ui("meltdown_disabled");
        if (state.sandboxIntensity() > 0) return ui("overdrive_armed");
        if (state.sandboxProgress() > 0) return ui("overdrive_paused");
        return ui(state.manualSandbox() ? "overdrive_disarmed" : "select_manual");
    }

    private void hazards(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        boolean enabled = state.has(NuclearInstrumentation.SANDBOX_ENABLED);
        Stage stage = state.sandboxStage();
        int progress = state.sandboxProgress();
        int color = stage.ordinal() >= Stage.CRITICAL.ordinal() ? RED : progress > 0 ? AMBER : ACCENT;
        text(g, ui("stage." + key(stage)), 10, 57, 167, color);
        right(g, ui("damage", state.damage()), 304, 57, 125, state.damage() > 0 ? RED : MUTED);
        g.fill(10, 70, 304, 75, PANEL);
        g.fill(10, 70, 10 + progress * 294 / 100, 75, color);
        text(g, sandboxStatus(state), 10, 80, 198, enabled ? color : MUTED);
        right(g, ui("progress", progress), 304, 80, 96, MUTED);
        if (enabled || progress > 0) {
            for (int i = 0; i < NuclearSandbox.EFFECTS.length; i++) {
                boolean active = (state.sandboxEffects() & 1 << i) != 0;
                int x = 10 + 150 * (i / 5);
                int y = 95 + 13 * (i % 5);
                text(g, ui("effect." + i), x, y, 109, TEXT);
                right(g, enabled(active), x + 144, y, 30, active ? ACCENT : MUTED);
            }
        } else text(g, ui("sandbox_protected"), 10, 103, 294, MUTED);
    }

    private void history(GuiGraphicsExtractor g, NuclearInstrumentation state, int mouseX, int mouseY) {
        var events = state.diagnostics().history();
        text(g, ui("game_tick"), 10, 58, 55, MUTED);
        text(g, ui("raised"), 69, 58, 111, AMBER);
        text(g, ui("cleared"), 185, 58, 119, ACCENT);
        rule(g, 70);
        if (events.isEmpty()) text(g, label("no_history"), 10, 76, 294, MUTED);
        int y = 76;
        for (var event : events) {
            var raised = alarmChanges(event.raised());
            var cleared = alarmChanges(event.cleared());
            text(g, Component.literal(Long.toString(event.tick())), 10, y, 56, MUTED);
            text(g, raised, 69, y, 111, AMBER);
            text(g, cleared, 185, y, 119, ACCENT);
            if ((font.width(raised) > 111 || font.width(cleared) > 119) && isHovering(10, y, 294, 10, mouseX, mouseY))
                g.setTooltipForNextFrame(raised.copy().append("  /  ").append(cleared), mouseX, mouseY);
            y += 11;
        }
        rule(g, 166);
        reading(g, 10, 173, "lifetime", state.totalWork());
        reading(g, 160, 173, "stability", state.stability() + "%");
    }

    private static Component alarmChanges(int mask) {
        var changes = Component.empty();
        for (var alarm : NuclearOperation.Alarm.values()) {
            if ((mask & NuclearOperation.bit(alarm)) == 0) continue;
            if (!changes.getSiblings().isEmpty()) changes.append(", ");
            changes.append(enumKey("alarm_short", alarm));
        }
        return changes.getSiblings().isEmpty() ? Component.literal("—") : changes;
    }

    private void metric(GuiGraphicsExtractor g, int column, int y, String name, Component value, int color) {
        int x = 10 + column * 99;
        g.fill(x, y, x + 96, y + 26, PANEL);
        g.fill(x, y, x + 1, y + 26, color);
        text(g, ui(name), x + 6, y + 3, 86, MUTED);
        text(g, value, x + 6, y + 15, 86, color);
    }

    private void status(GuiGraphicsExtractor g, int x, int y, String name, Component value, int color) {
        g.fill(x, y - 1, x + 144, y + 10, PANEL);
        text(g, ui(name), x + 3, y, 44, MUTED);
        text(g, value, x + 49, y, 92, color);
    }

    private void line(GuiGraphicsExtractor g, String name, Component value, int y, int color) {
        text(g, ui(name), 10, y, 69, MUTED);
        text(g, value, 81, y, 223, color);
    }

    private void reading(GuiGraphicsExtractor g, int x, int y, String name, Object value) {
        text(g, label("reading." + name, value), x, y, Math.min(143, 304 - x), TEXT);
    }

    private void rule(GuiGraphicsExtractor g, int y) {
        g.fill(10, y, 304, y + 1, LINE);
    }

    private void right(GuiGraphicsExtractor g, Component component, int end, int y, int width, int color) {
        String clipped = fit(component, width);
        g.text(font, clipped, end - font.width(clipped), y, color, false);
    }

    private void text(GuiGraphicsExtractor g, Component component, int x, int y, int width, int color) {
        g.text(font, fit(component, width), x, y, color, false);
    }

    private void wrapped(GuiGraphicsExtractor g, Component component, int x, int y, int width, int color) {
        var lines = font.split(component, width);
        for (int i = 0; i < Math.min(2, lines.size()); i++)
            g.text(font, lines.get(i), x, y + 10 * i, color, false);
    }

    private String fit(Component component, int width) {
        String value = component.getString();
        return font.width(value) <= width ? value : font.plainSubstrByWidth(value, width - font.width("…")) + "…";
    }

    private static Component grade(int grade) { return Component.translatable("eln.nuclear.grade", grade); }
    private static Component electrical(NuclearGeneration output) {
        return output.electric() < 0 ? Component.literal("—") : watts(output.electric());
    }
    private static Component watts(int watts) { return Component.literal(Meters.watts(watts)); }
    private static String decimal(int value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }
    private static String time(int ticks) { return String.format(Locale.ROOT, "%.1f s", ticks / 20.0); }
    private static Component enabled(boolean enabled) { return label(enabled ? "enabled" : "disabled"); }
    private static Component connection(boolean connected) { return label(connected ? "connected" : "disconnected"); }
    private static String key(Enum<?> value) { return value.name().toLowerCase(Locale.ROOT); }
    private static Component label(String key, Object... args) { return Component.translatable(BOARD + key, args); }
    private static Component ui(String key, Object... args) { return label("ui." + key, args); }
    private static Component enumKey(String group, Enum<?> value) { return label(group + "." + key(value)); }
    private static Component commandLabel(NuclearOperatorCommand command) { return enumKey("command", command); }
    private static Component equipmentText(String key, Object... args) { return label("equipment." + key, args); }

    private static Component runtime(long seconds) {
        if (seconds < 0) return label("runtime_unavailable");
        if (seconds < 60) return Component.literal(seconds + " s");
        if (seconds < 3600) return Component.literal(seconds / 60 + "m " + seconds % 60 + "s");
        return Component.literal(seconds / 3600 + "h " + seconds / 60 % 60 + "m");
    }

    private final class ConsoleButton extends Button {
        private boolean selected, emergency, warning, navigation;

        ConsoleButton(Component message, int x, int y, int width, int height, Runnable action) {
            super(leftPos + x, topPos + y, width, height, message, ignored -> action.run(), DEFAULT_NARRATION);
        }

        void select(boolean selected) {
            this.selected = selected;
            active = !selected;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
            int x = getX(), y = getY(), right = x + getWidth(), bottom = y + getHeight();
            int accent = emergency ? RED : warning ? AMBER : ACCENT;
            boolean focused = isHoveredOrFocused();
            int border = selected || emergency || focused && active ? accent : LINE;
            int body = emergency && active ? 0xff723b36 : selected ? 0xff345754
                : active ? focused ? 0xff3a5454 : PANEL : DARK;
            g.fill(x, y, right, bottom, border);
            g.fill(x + 1, y + 1, right - 1, bottom - (selected ? 2 : 1), body);
            int color = selected || warning || emergency && active ? accent : active ? TEXT : MUTED;
            String line = navigation ? getMessage().getString() : fit(getMessage(), getWidth() - 5);
            int textWidth = font.width(line);
            int baseline = y + (getHeight() - 8) / 2;
            if (navigation && textWidth > getWidth() - 4) {
                float scale = (getWidth() - 4f) / textWidth;
                var pose = g.pose();
                pose.pushMatrix();
                pose.translate(x + 2, baseline).scale(scale, 1);
                g.text(font, line, 0, 0, color, false);
                pose.popMatrix();
            } else {
                g.text(font, line, x + (getWidth() - textWidth) / 2, baseline, color, false);
            }
        }
    }
}
