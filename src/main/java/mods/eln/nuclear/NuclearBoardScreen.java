package mods.eln.nuclear;

import mods.eln.client.gui.EaSlider;
import mods.eln.api.Meters;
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
    private enum Page { OVERVIEW, RODS, MANUAL, AUTO, SUPPLIES, ALARMS, FUEL, HISTORY, EQUIPMENT }
    private static final int[] TAB_WIDTHS = {28, 27, 39, 29, 36, 38, 32, 28, 32};
    private static final int TEXT = 0xffe8ded0;
    private static final int MUTED = 0xffb4c4c3;
    private static final int GREEN = 0xff9ed4a7;
    private static final int AMBER = 0xffeeb16e;
    private static final int RED = 0xffff8c82;
    private final EnumMap<NuclearOperatorCommand, AbstractWidget> controls = new EnumMap<>(NuclearOperatorCommand.class);
    private Page page;
    private boolean hazardPage;
    private boolean fluidPage;
    private NuclearFluidControls fluidControls;
    private Button sandboxActivation;
    private EaSlider sandboxIntensity;
    private Button sandboxOverdrive;
    private NuclearEquipmentLinks.Role equipmentRole = NuclearEquipmentLinks.Role.INLET;
    private Button linkEquipment, unlinkEquipment, automaticEquipment, lessEquipment, moreEquipment;
    private EaSlider equipmentSetting;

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
        equipmentSetting = null;
        sandboxActivation = null;
        sandboxIntensity = null;
        sandboxOverdrive = null;
        fluidControls = null;
        int tabX = 8;
        for (Page candidate : Page.values()) {
            Component label = textKey(candidate);
            Component shortLabel = switch (candidate) {
                case HISTORY -> Component.translatable("eln.nuclear.board.page.history_short");
                case EQUIPMENT -> Component.translatable("eln.nuclear.board.page.equipment_short");
                default -> label;
            };
            int tabWidth = TAB_WIDTHS[candidate.ordinal()];
            var widget = addRenderableWidget(Button.builder(shortLabel, ignored -> {
                page = candidate;
                hazardPage = false;
                fluidPage = false;
                rebuildBoardWidgets();
            }).bounds(leftPos + tabX, topPos + 28, tabWidth, 19).tooltip(Tooltip.create(label)).build());
            widget.active = hazardPage || fluidPage || candidate != page;
            tabX += tabWidth + 1;
        }
        if (menu.device().board() || menu.device() == NuclearBoardContent.Device.EMERGENCY) {
            command(NuclearOperatorCommand.AZ5, 251, 193, 54);
        }
        if (menu.device().board()) {
            addRenderableWidget(Button.builder(Component.literal(hazardPage ? "Back" : "Hazards"), ignored -> {
                hazardPage = !hazardPage;
                fluidPage = false;
                rebuildBoardWidgets();
            }).bounds(leftPos + 241, topPos + 6, 64, 17).build());
            addRenderableWidget(Button.builder(Component.literal(fluidPage ? "Back" : "Fluid controls"), ignored -> {
                fluidPage = !fluidPage;
                hazardPage = false;
                rebuildBoardWidgets();
            }).bounds(leftPos + 162, topPos + 6, 75, 17).build());
            if (fluidPage) {
                fluidControls = new NuclearFluidControls(leftPos, topPos + 69, true, this::addRenderableWidget,
                    value -> send(NuclearOperatorCommand.FLUID_ACTION, value));
            } else if (hazardPage) {
                sandboxActivation = addRenderableWidget(Button.builder(Component.literal("Arm instability"),
                    ignored -> toggleSandbox())
                    .bounds(leftPos + 10, topPos + 166, 124, 20).build());
                sandboxIntensity = addRenderableWidget(new EaSlider(leftPos + 140, topPos + 166, 164, 0, 100, 1,
                    readings().sandboxIntensity(), value -> Component.literal("Instability intensity " + (int) value + "%"),
                    value -> send(NuclearOperatorCommand.SANDBOX_INTENSITY, (int) value)));
            } else switch (page) {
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
                    sandboxButton();
                }
                case MANUAL -> {
                    slider(NuclearOperatorCommand.MASTER, 10, 94, 144);
                    slider(NuclearOperatorCommand.LIMIT, 160, 94, 144);
                    command(NuclearOperatorCommand.TOGGLE_FUEL, 10, 124, 144);
                    command(NuclearOperatorCommand.TOGGLE_WASTE, 160, 124, 144);
                    command(NuclearOperatorCommand.LOAD_ASSEMBLY, 10, 147, 144);
                    command(NuclearOperatorCommand.TAKE_SPENT, 160, 147, 144);
                    slider(NuclearOperatorCommand.AUXILIARY, 10, 169, 144);
                    sandboxButton();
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
                case FUEL -> command(NuclearOperatorCommand.TOGGLE_REFUEL, 10, 166, 144);
                case EQUIPMENT -> equipmentWidgets();
                default -> { }
            }
        }
        refresh();
    }

    private void sandboxButton() {
        sandboxOverdrive = addRenderableWidget(Button.builder(Component.literal("Sandbox Overdrive"), ignored -> toggleSandbox())
            .bounds(leftPos + 10, topPos + 193, 124, 20).build());
    }

    private void toggleSandbox() {
        send(NuclearOperatorCommand.SANDBOX_INTENSITY, readings().sandboxIntensity() == 0 ? 25 : 0);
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

    private NuclearEquipmentLinks.Reading equipmentReading() {
        var panel = menu.panel();
        return panel == null ? NuclearEquipmentLinks.Reading.UNLINKED : panel.equipmentReadings().get(equipmentRole.ordinal());
    }

    private void equipmentWidgets() {
        int x = 10;
        for (var role : NuclearEquipmentLinks.Role.values()) {
            var button = addRenderableWidget(Button.builder(equipmentText(role.key()), ignored -> {
                equipmentRole = role;
                rebuildBoardWidgets();
            }).bounds(leftPos + x, topPos + 67, 58, 18).build());
            button.active = role != equipmentRole;
            x += 59;
        }
        int role = equipmentRole.ordinal();
        equipmentSetting = addRenderableWidget(new EaSlider(leftPos + 42, topPos + 135, 229, 0, 100, 1,
            equipmentReading().requested(), value -> Component.translatable("eln.nuclear.board.equipment.request", (int) value),
            value -> send(NuclearOperatorCommand.EQUIPMENT_SET, role * 101 + (int) value)));
        lessEquipment = equipmentButton("less", 10, 135, 30, () -> adjustEquipment(-5));
        moreEquipment = equipmentButton("more", 273, 135, 30, () -> adjustEquipment(5));
        linkEquipment = equipmentButton("link", 10, 161, 81, () -> send(NuclearOperatorCommand.EQUIPMENT_LINK, role));
        unlinkEquipment = equipmentButton("unlink", 94, 161, 81, () -> send(NuclearOperatorCommand.EQUIPMENT_UNLINK, role));
        automaticEquipment = equipmentButton("auto", 178, 161, 125, () -> send(NuclearOperatorCommand.EQUIPMENT_AUTO, role));
    }

    private Button equipmentButton(String name, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(equipmentText(name), ignored -> action.run())
            .bounds(leftPos + x, topPos + y, width, 19).build());
    }

    private void adjustEquipment(int delta) {
        var reading = equipmentReading();
        int target = reading.switchOnly() ? delta < 0 ? 0 : 100 : Math.clamp(reading.requested() + delta, 0, 100);
        send(NuclearOperatorCommand.EQUIPMENT_SET, equipmentRole.ordinal() * 101 + target);
    }

    private static Component equipmentText(String key) {
        return Component.translatable("eln.nuclear.board.equipment." + key);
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
            var selectedMode = switch (command) {
                case MANUAL -> NuclearOperation.Mode.MANUAL;
                case AUTOMATIC -> NuclearOperation.Mode.AUTOMATIC;
                default -> null;
            };
            boolean selected = state.available() && selectedMode == state.selected();
            widget.active = switch (command) {
                case LAMP_TEST -> menu.installer();
                case START -> menu.operator() && state.has(NuclearInstrumentation.READY);
                case RESET -> menu.operator() && state.has(NuclearInstrumentation.CAN_RESET);
                case MANUAL, AUTOMATIC -> menu.operator() && state.available() && !state.failed() && !selected
                    && NuclearOperation.allowsModeChange(selectedMode, emergency, state.trip(),
                        state.has(NuclearInstrumentation.SANDBOX_ENABLED));
                case AZ5, ACKNOWLEDGE, STOP, LOAD_ASSEMBLY, TAKE_SPENT -> menu.operator() && state.available();
                case BANK_A, BANK_B, BANK_C, BANK_D, MASTER, HOLD, AUXILIARY -> menu.operator() && !emergency
                    && !state.failed() && state.selected() == NuclearOperation.Mode.MANUAL;
                case DEMAND -> menu.operator() && state.available() && !emergency && !state.failed()
                    && state.selected() == NuclearOperation.Mode.AUTOMATIC;
                default -> menu.operator() && state.available() && !emergency && !state.failed();
            };
            if (selectedMode != null) widget.setMessage(selected ? selected(commandLabel(command)) : commandLabel(command));
            if (widget instanceof EaSlider slider) slider.setFromDevice(sliderValue(command, state));
            if (command == NuclearOperatorCommand.RESET) {
                var hint = !state.available() ? NuclearCommandFeedback.UNAVAILABLE.text()
                    : !menu.operator() ? NuclearCommandFeedback.UNAUTHORIZED.text()
                    : state.has(NuclearInstrumentation.CAN_RESET) ? Component.translatable("eln.nuclear.board.tip.reset")
                    : NuclearCommandFeedback.RESET.text();
                widget.setTooltip(Tooltip.create(hint));
            }
            if (command == NuclearOperatorCommand.TOGGLE_FUEL || command == NuclearOperatorCommand.TOGGLE_WASTE
                || command == NuclearOperatorCommand.TOGGLE_REFUEL) {
                int flag = switch (command) {
                    case TOGGLE_FUEL -> NuclearInstrumentation.FUEL_LOADING;
                    case TOGGLE_WASTE -> NuclearInstrumentation.WASTE_EXTRACTION;
                    default -> NuclearInstrumentation.AUTO_REFUEL;
                };
                widget.setMessage(Component.translatable("eln.nuclear.board.toggle", commandLabel(command),
                    Component.translatable(state.has(flag) ? "eln.nuclear.board.enabled" : "eln.nuclear.board.disabled")));
            }
        }
        if (fluidControls != null) {
            var panel = menu.panel();
            fluidControls.refresh(panel == null ? NuclearFluidModule.Readings.OFFLINE : panel.fluidReadings(),
                menu.fluidOperator(), menu.operator() && menu.installer(), panel != null && panel.hasFluidModule());
        }
        boolean armed = state.sandboxIntensity() > 0;
        boolean canAdjust = menu.operator() && state.available() && !state.failed() && (state.sandboxEffects() & 4) != 0;
        boolean canToggle = canAdjust && (armed ? state.sandboxProgress() < 85 : state.manualSandbox());
        if (sandboxActivation != null) {
            sandboxActivation.active = canToggle;
            sandboxActivation.setMessage(Component.literal(armed ? "Disarm Overdrive" : "Arm instability"));
            sandboxActivation.setTooltip(Tooltip.create(Component.literal(sandboxStatus(state))));
            sandboxIntensity.active = canAdjust && (armed || state.manualSandbox()) && state.sandboxProgress() > 0;
            sandboxIntensity.setFromDevice(state.sandboxIntensity());
        }
        if (sandboxOverdrive != null) {
            sandboxOverdrive.active = canToggle;
            sandboxOverdrive.setMessage(Component.literal(armed ? "Disarm Overdrive" : "Sandbox Overdrive"));
            sandboxOverdrive.setTooltip(Tooltip.create(Component.literal(sandboxStatus(state))));
        }
        if (equipmentSetting != null) {
            var reading = equipmentReading();
            boolean adjustable = menu.operator() && reading.status() == NuclearEquipmentLinks.Status.READY;
            equipmentSetting.active = adjustable && !reading.switchOnly();
            equipmentSetting.setFromDevice(reading.requested());
            lessEquipment.active = adjustable && reading.requested() > 0;
            moreEquipment.active = adjustable && reading.requested() < 100;
            automaticEquipment.active = adjustable && !reading.automatic() && !state.manualSandbox();
            automaticEquipment.setMessage(reading.automatic() && !state.manualSandbox()
                ? selected(equipmentText("auto")) : equipmentText("auto"));
            linkEquipment.active = menu.installer() && menu.operator();
            unlinkEquipment.active = linkEquipment.active && reading.status() != NuclearEquipmentLinks.Status.UNLINKED;
        }
    }

    private static Component selected(Component label) {
        return Component.translatable("eln.nuclear.board.selected", label);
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
        if (!hazardPage && !fluidPage) {
            int tab = 8;
            for (int i = 0; i < page.ordinal(); i++) tab += TAB_WIDTHS[i] + 1;
            fill(graphics, tab, 46, tab + TAB_WIDTHS[page.ordinal()], 48, AMBER);
        }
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
        draw(g, menu.device().board() ? Component.literal("Advanced Reactor Board") : title, 10, 10, 149, TEXT);
        if (!state.available()) {
            var link = panel == null ? NuclearPanelEntity.Link.UNAVAILABLE : panel.link();
            if (menu.device().board()) draw(g, link.text(), 10, 53, 288, AMBER);
            else draw(g, link.text(), 222, 10, 81, AMBER);
            if (fluidPage && panel != null) {
                NuclearFluidControls.labels(g, font, 69, panel.fluidReadings());
            } else if (!hazardPage) {
                if (panel != null && panel.target() != null)
                    draw(g, NuclearPanelItem.address(panel.target()), 10, 66, 293, MUTED);
                draw(g, Component.translatable("eln.nuclear.board.unavailable"), 10, 80, 288, AMBER);
                draw(g, Component.translatable("eln.nuclear.board.bind_tip"), 10, 94, 288, MUTED);
            }
        } else {
            boolean sandbox = state.has(NuclearInstrumentation.SANDBOX_ENABLED);
            if (!menu.device().board()) draw(g, Component.translatable(sandbox ? "eln.nuclear.board.sandbox_on" : "eln.nuclear.board.sandbox_off"),
                222, 10, 81, sandbox ? AMBER : MUTED);
            operatingMode(g, state);
            if (fluidPage) {
                var fluid = panel.fluidReadings();
                NuclearFluidControls.labels(g, font, 69, fluid);
                String status = !panel.hasFluidModule() ? "No fluid module linked"
                    : !fluid.available() ? "Linked module unavailable"
                    : !menu.fluidOperator() ? "Module access is read-only"
                    : fluid.remote() ? "Remote commands authorized" : "Module in Local mode";
                draw(g, Component.literal(status), 10, 179, 292, fluid.available() && menu.fluidOperator() ? GREEN : AMBER);
            } else if (hazardPage) hazardReadings(g, state);
            else switch (page) {
                case OVERVIEW -> overview(g, state);
                case RODS -> rods(g, state);
                case MANUAL -> {
                    draw(g, Component.literal("Rod request " + power(state.generation().requestedThermal())
                        + "  ·  Thermal " + power(state.generation().actualThermal())), 10, 70, 288, TEXT);
                    draw(g, Component.translatable("eln.nuclear.board.manual_help"), 10, 82, 288, MUTED);
                    draw(g, Component.translatable("eln.nuclear.board.aux_signal", state.auxiliarySignal()), 160, 174, 143, MUTED);
                }
                case AUTO -> {
                    row(g, "mode", enumKey("mode", state.mode()), 70);
                    row(g, "trip", enumKey("trip", state.trip()), 83);
                    row(g, "automatic", automaticStatus(state), 96);
                    draw(g, Component.translatable("eln.nuclear.board.auto_help"), 10, 176, 288, MUTED);
                }
                case SUPPLIES -> {
                    var supply = state.diagnostics();
                    fuelColumn(g, "water_minimum", state.water() + "% / " + supply.minimumWater() + "%", 10, 70);
                    fuelColumn(g, "inlet_connection", connection(supply.inletConnected()), 10, 82);
                    fuelColumn(g, "coolant", state.coolant() + " g/s", 10, 94);
                    fuelColumn(g, "shell", state.temperature() + " K", 10, 106);
                    fuelColumn(g, "outlet_connection", connection(supply.outletConnected()), 160, 70);
                    fuelColumn(g, "pressure", decimal(state.pressure()) + " bar", 160, 82);
                    fuelColumn(g, "steam", decimal(state.steam()) + " mB/s", 160, 94);
                    fuelColumn(g, "source_pressure", decimal(state.generation().sourcePressure()) + " bar", 160, 106);
                    limits(g, state);
                }
                case ALARMS -> alarms(g, state);
                case HISTORY -> history(g, state);
                case EQUIPMENT -> equipment(g);
                case FUEL -> fuel(g, state);
            }
        }
        int result = menu.result();
        draw(g, result != 0 ? menu.feedback() : sandboxOverdrive != null && state.available() ? Component.literal(sandboxStatus(state))
            : Component.translatable(menu.operator() ? "eln.nuclear.board.authorized" : "eln.nuclear.board.read_only"),
            sandboxOverdrive == null ? 10 : 139, 200, sandboxOverdrive == null ? 233 : 106, result < 0 ? RED : MUTED);
    }

    private String sandboxStatus(NuclearInstrumentation state) {
        if (!state.available()) return "Reactor unavailable";
        if (!state.has(NuclearInstrumentation.SANDBOX_ENABLED)) return "Sandbox disabled";
        if ((state.sandboxEffects() & 4) == 0) return "Instability disabled";
        if (state.failed()) return "Chassis failed";
        if (!menu.operator()) return "Read-only";
        if (state.sandboxProgress() >= 85) return "Meltdown committed";
        if (state.sandboxIntensity() == 0)
            return !state.manualSandbox() ? "Select Manual to arm" : state.sandboxProgress() > 0 ? "Disarmed · paused" : "Overdrive disarmed";
        if ((state.sandboxEffects() & 8) == 0 && state.sandboxProgress() >= 84) return "Meltdown disabled";
        return "Armed · " + state.sandboxProgress() + "% progress";
    }

    private void hazardReadings(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        String[] stages = { "Normal", "Instability warning", "Escalating damage", "Critical instability", "Meltdown", "Terminal destruction" };
        int stage = state.sandboxStage().ordinal();
        draw(g, Component.literal(stages[stage] + " · " + state.sandboxProgress() + "%"), 10, 70, 290,
            stage >= 3 ? RED : stage > 0 ? AMBER : GREEN);
        var effects = mods.eln.nuclear.hazard.NuclearSandbox.EFFECTS;
        for (int i = 0; i < effects.length; i++) {
            boolean active = (state.sandboxEffects() & 1 << i) != 0;
            draw(g, Component.literal(effects[i] + " · " + (active ? "On" : "Off")),
                10 + 150 * (i / 5), 85 + 13 * (i % 5), 144, active ? GREEN : MUTED);
        }
        draw(g, Component.literal("Chassis damage " + state.damage() + "%  ·  " + sandboxStatus(state)),
            10, 151, 292, stage >= 3 ? RED : TEXT);
    }

    private void operatingMode(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        String key;
        int color;
        if (state.failed()) {
            key = "failed";
            color = RED;
        } else if (state.has(NuclearInstrumentation.EMERGENCY)) {
            key = state.trip() == NuclearOperation.Trip.EMERGENCY_BUTTON ? "emergency" : "tripped";
            color = RED;
        } else if (state.manualSandbox()) {
            key = "sandbox";
            color = AMBER;
        } else {
            key = state.selected() == NuclearOperation.Mode.MANUAL ? "manual" : "auto";
            color = GREEN;
        }
        draw(g, Component.translatable("eln.nuclear.board.operating_mode." + key), 10, 53, 293, color);
    }

    private static Component automaticStatus(NuclearInstrumentation state) {
        String key;
        if (state.has(NuclearInstrumentation.EMERGENCY)) key = "tripped";
        else if (state.mode() != NuclearOperation.Mode.AUTOMATIC) key = "idle";
        else if (state.diagnostics().autoLimit() != NuclearOperation.AutoLimit.NONE)
            key = key(state.diagnostics().autoLimit());
        else if (state.demand() == 0 || state.limit() == 0) key = "zero_demand";
        else if (state.positions() != state.targets()) key = "positioning";
        else key = "tracking";
        return Component.translatable("eln.nuclear.board.automatic." + key);
    }

    private void overview(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var power = state.generation();
        fuelColumn(g, "mode", enumKey("mode", state.mode()), 10, 69);
        fuelColumn(g, "grade", state.grade() == 0 ? "—" : state.grade(), 160, 69);
        fuelColumn(g, "rated_power", power(power.ratedThermal()), 10, 82);
        fuelColumn(g, "requested", power(power.requestedThermal()), 10, 94);
        fuelColumn(g, "output", power(power.actualThermal()), 10, 106);
        fuelColumn(g, "turbine_power", power.electric() < 0 ? "—" : power(power.electric()), 160, 82);
        fuelColumn(g, "net_power", power.netAvailable() ? power(power.net()) : "—", 160, 94);
        fuelColumn(g, "fuel_percent", String.format(Locale.ROOT, "%.1f%%", 100 * state.fuel().remainingFraction(state.charge())), 160, 106);
        draw(g, Component.translatable("eln.nuclear.board.power_limits", Integer.bitCount(power.limits())), 10, 121, 288,
            power.limits() == 0 ? GREEN : AMBER);
        if (state.selected() == NuclearOperation.Mode.MANUAL)
            draw(g, Component.literal("Adjust withdrawal on Manual or Rods"), 10, 142, 144, MUTED);
        Component alarm = state.alarms() == 0 ? Component.translatable("eln.nuclear.board.no_alarms")
            : Component.translatable("eln.nuclear.board.alarm_count", Integer.bitCount(state.alarms()));
        draw(g, alarm, 163, 141, 139, state.alarms() == 0 ? GREEN : AMBER);
    }

    private void limits(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        int flags = state.generation().limits();
        draw(g, Component.translatable("eln.nuclear.board.power_limits_heading"), 10, 121, 288, TEXT);
        if (flags == 0) draw(g, Component.translatable("eln.nuclear.board.no_limits"), 10, 134, 288, GREEN);
        int index = 0;
        for (var limit : NuclearGeneration.Limit.values()) {
            if ((flags & limit.bit()) == 0) continue;
            draw(g, enumKey("power_limit", limit), 10 + index / 5 * 98, 134 + index % 5 * 10, 97, AMBER);
            index++;
        }
    }

    private static String power(int watts) { return Meters.watts(watts); }

    private void fuel(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var fuel = state.fuel();
        row(g, "fuel_work", fuelWork(state), 70);
        fuelColumn(g, "fresh", fuel.fresh(), 10, 82);
        fuelColumn(g, "spent_count", fuel.spent() + " / " + fuel.spentCapacity() + (fuel.pending() ? " (+1)" : ""), 160, 82);
        fuelColumn(g, "fuel_loading", enabled(state.has(NuclearInstrumentation.FUEL_LOADING)), 10, 94);
        fuelColumn(g, "spent_extraction", enabled(state.has(NuclearInstrumentation.WASTE_EXTRACTION)), 160, 94);
        fuelColumn(g, "assembly_runtime", runtime(fuel.assemblySeconds()), 10, 106);
        fuelColumn(g, "supply_runtime", runtime(fuel.supplySeconds()), 160, 106);
        fuelColumn(g, "consumption", String.format(Locale.ROOT, "%.1f work/s", state.work() / 5.0), 10, 118);
        fuelColumn(g, "cycles", fuel.cycles(), 160, 118);
        row(g, "trip", enumKey("trip", state.trip()), 130);
        row(g, "last_refuel", fuel.lastGrade() == 0 ? enumKey("trip", NuclearOperation.Trip.NONE)
            : Component.translatable("eln.nuclear.board.refuel_event", fuel.lastGrade(), fuel.lastTick()), 142);
        row(g, "lifetime", state.totalWork(), 154);
        draw(g, enumKey("mode", state.mode()), 160, 172, 143, MUTED);
    }

    private void fuelColumn(GuiGraphicsExtractor g, String key, Object value, int x, int y) {
        draw(g, Component.translatable("eln.nuclear.board.reading." + key, value), x, y, 143, TEXT);
    }

    private static String fuelWork(NuclearInstrumentation state) {
        return String.format(Locale.ROOT, "%.1f%% · %,d work", 100 * state.fuel().remainingFraction(state.charge()), state.charge());
    }

    private static Component enabled(boolean enabled) {
        return Component.translatable(enabled ? "eln.nuclear.board.enabled" : "eln.nuclear.board.disabled");
    }

    private static Component runtime(long seconds) {
        if (seconds < 0) return Component.translatable("eln.nuclear.board.runtime_unavailable");
        if (seconds < 60) return Component.literal(seconds + " s");
        if (seconds < 3600) return Component.literal(seconds / 60 + "m " + seconds % 60 + "s");
        return Component.literal(seconds / 3600 + "h " + seconds / 60 % 60 + "m");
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
        int y = 81;
        draw(g, Component.translatable("eln.nuclear.board.active_alarms"), 10, 69, 145, TEXT);
        for (var alarm : NuclearOperation.Alarm.values()) {
            int bit = NuclearOperation.bit(alarm);
            if ((state.alarms() & bit) == 0) continue;
            var label = alarm == NuclearOperation.Alarm.LOW_WATER && state.manualSandbox()
                ? Component.translatable("eln.nuclear.board.low_water_warning") : enumKey("alarm", alarm);
            draw(g, label, 10, y, 145, (state.acknowledged() & bit) == 0 ? AMBER : MUTED);
            y += 10;
        }
        if (y == 81) draw(g, Component.translatable("eln.nuclear.board.no_alarms"), 10, y, 145, GREEN);
        draw(g, enumKey("trip", state.trip()), 10, 154, 143, MUTED);
        var status = state.diagnostics();
        int blockers = status.resetBlocks();
        draw(g, Component.translatable(!menu.operator() ? "eln.nuclear.board.reset.read_only"
            : blockers == 0 ? "eln.nuclear.board.reset.ready" : "eln.nuclear.board.reset.blocked"),
            155, 69, 143, blockers == 0 && menu.operator() ? GREEN : AMBER);
        y = 81;
        for (var block : NuclearDiagnostics.ResetBlock.values()) {
            if ((blockers & block.bit()) == 0) continue;
            Component text = switch (block) {
                case RESIDUAL -> block.text().copy().append(" · " + time(status.residualTicks()));
                case HOLD -> block.text().copy().append(" · " + time(status.holdTicks()));
                case HOT -> block.text().copy().append(" · " + state.temperature() + " K");
                case LOW_WATER -> block.text().copy().append(" · " + state.water() + "%");
                default -> block.text();
            };
            draw(g, text, 155, y, 143, MUTED);
            y += 9;
        }
    }

    private void history(GuiGraphicsExtractor g, NuclearInstrumentation state) {
        var events = state.diagnostics().history();
        if (events.isEmpty()) {
            draw(g, Component.translatable("eln.nuclear.board.no_history"), 10, 71, 288, MUTED);
            return;
        }
        int y = 71;
        for (var event : events) {
            draw(g, Component.literal(Long.toString(event.tick())), 10, y, 53, MUTED);
            draw(g, alarmChanges(event.raised(), "+"), 65, y, 115, AMBER);
            draw(g, alarmChanges(event.cleared(), "−"), 183, y, 119, GREEN);
            y += 13;
        }
    }

    private void equipment(GuiGraphicsExtractor g) {
        var reading = equipmentReading();
        draw(g, Component.translatable("eln.nuclear.board.equipment.status", equipmentText(key(reading.status()))),
            10, 92, 292, reading.status() == NuclearEquipmentLinks.Status.READY ? GREEN : AMBER);
        if (reading.status() == NuclearEquipmentLinks.Status.READY || reading.status() == NuclearEquipmentLinks.Status.EXTERNAL) {
            row(g, equipmentRole == NuclearEquipmentLinks.Role.LOAD ? "equipment_load" : "equipment_actual",
                reading.actual() + "%", 107);
            if (equipmentRole != NuclearEquipmentLinks.Role.INLET && equipmentRole != NuclearEquipmentLinks.Role.OUTLET)
                row(g, "equipment_power", reading.watts() + " W", 119);
            String mode = reading.automatic() ? readings().manualSandbox() ? "auto_paused" : "auto_mode" : "manual_mode";
            draw(g, equipmentText(mode), 188, 107, 116, MUTED);
        }
    }

    private static Component alarmChanges(int mask, String prefix) {
        var changes = Component.empty();
        for (var alarm : NuclearOperation.Alarm.values()) {
            if ((mask & NuclearOperation.bit(alarm)) == 0) continue;
            if (!changes.getSiblings().isEmpty()) changes.append(", ");
            changes.append(prefix).append(enumKey("alarm_short", alarm));
        }
        return changes;
    }

    private void row(GuiGraphicsExtractor g, String key, Object value, int y) {
        draw(g, Component.translatable("eln.nuclear.board.reading." + key, value), 10, y, 288, TEXT);
    }

    private static String decimal(int value) { return String.format(Locale.ROOT, "%.2f", value / 100.0); }
    private static String time(int ticks) { return String.format(Locale.ROOT, "%.1f s", ticks / 20.0); }
    private static Component connection(boolean connected) {
        return Component.translatable("eln.nuclear.board." + (connected ? "connected" : "disconnected"));
    }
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
