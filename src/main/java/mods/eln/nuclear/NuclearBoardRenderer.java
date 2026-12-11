package mods.eln.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.anim.Led;
import mods.eln.anim.Travel;
import mods.eln.api.Meters;
import mods.eln.client.FrameTime;
import mods.eln.client.render.GlSubmit;
import mods.eln.gl.GL11;
import mods.eln.gl.GlFrame;
import mods.eln.misc.Direction;
import mods.eln.misc.Obj3D;
import mods.eln.misc.UtilsClient;
import mods.eln.nuclear.layout.BoardLayout;
import mods.eln.nuclear.layout.BoardLayout.Control;
import mods.eln.nuclear.layout.BoardLayout.Gauge;
import mods.eln.nuclear.layout.BoardLayout.Lamp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.WeakHashMap;

public final class NuclearBoardRenderer implements BlockEntityRenderer<NuclearBoardEntity, NuclearBoardRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Direction front;
        NuclearBoardContent.Device device;
        NuclearInstrumentation readings;
        List<NuclearEquipmentLinks.Reading> equipment;
        NuclearFluidModule.Readings fluid;
        boolean hasModule;
        Motion motion;
        boolean test;
        boolean root;
    }

    private static final class Motion {
        final Travel[] rods = new Travel[BoardLayout.MASTER + 1];
        final Travel[] toggles = {Travel.smooth(.07), Travel.smooth(.07)};
        final EnumMap<Gauge, Travel> needles = new EnumMap<>(Gauge.class);
        final Travel push = Travel.smooth(.055);
        int serial;
        int pressed = -1;
        float duration;
        boolean primed;

        Motion() {
            for (int i = 0; i < rods.length; i++) rods[i] = Travel.smooth(.14);
            for (Gauge gauge : Gauge.values()) needles.put(gauge, Travel.smooth(.18));
        }

        void update(NuclearBoardEntity board, NuclearInstrumentation readings) {
            float dt = FrameTime.get();
            if (board.pressSerial() != serial) {
                serial = board.pressSerial();
                pressed = board.pressed();
                duration = primed ? .19f : 0;
            }
            duration = Math.max(0, duration - dt);
            push.to(duration > 0).step(dt);
            int sum = 0;
            for (int bank = 0; bank < BoardLayout.MASTER; bank++) {
                int value = readings.position(bank);
                sum += value;
                move(rods[bank], value / 100.0, dt);
            }
            move(rods[BoardLayout.MASTER], sum / 400.0, dt);
            move(toggles[0], readings.has(NuclearInstrumentation.FUEL_LOADING) ? 1 : 0, dt);
            move(toggles[1], readings.has(NuclearInstrumentation.WASTE_EXTRACTION) ? 1 : 0, dt);
            for (var gauge : Gauge.values()) move(needles.get(gauge), gaugeValue(gauge, readings), dt);
            primed = readings.available();
        }

        private void move(Travel travel, double target, float dt) {
            travel.target(Math.clamp(target, 0, 1));
            if (primed) travel.step(dt);
            else travel.snap();
        }
    }

    private static final EnumMap<NuclearBoardContent.Device, Obj3D> MODELS = new EnumMap<>(NuclearBoardContent.Device.class);
    private final WeakHashMap<NuclearBoardEntity, Motion> motions = new WeakHashMap<>();

    private static Obj3D model(NuclearBoardContent.Device device) {
        return MODELS.computeIfAbsent(device, key -> NuclearGeometry.model(key.id));
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(NuclearBoardEntity board, State state, float partialTicks, Vec3 position,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(board, state, partialTicks, position, breakProgress);
        state.root = board.root();
        if (!state.root) return;
        state.front = board.front();
        state.device = board.device();
        state.test = board.lampTest();
        state.readings = board.instruments();
        state.equipment = board.equipmentReadings();
        state.fluid = board.fluidReadings();
        state.hasModule = board.hasFluidModule();
        state.motion = motions.computeIfAbsent(board, ignored -> new Motion());
        state.motion.update(board, state.readings);
        if (board.getLevel() != null) {
            state.lightCoords = LightCoordsUtil.max(state.lightCoords,
                LightCoordsUtil.getLightCoords(board.getLevel(), board.getBlockPos().relative(state.front.toEnumFacing())));
        }
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.root) return;
        var frame = GlSubmit.openBlock(pose);
        try {
            GL11.glTranslatef(.5f, .5f, .5f);
            state.front.glRotateXnRef();
            UtilsClient.glDefaultColor();
            boolean flash = System.nanoTime() / 250_000_000L % 2 == 0;
            draw(state.device, state.readings, state.motion, state.test, flash);
            if (state.device.main()) {
                drawWingControls(model(state.device), state);
                drawConsoleWings(state.readings, state.equipment.get(NuclearEquipmentLinks.Role.LOAD.ordinal()));
                drawWingSettings(state);
            }
        } finally {
            GlFrame.close();
        }
        GlSubmit.submit(frame, pose, collector, state.lightCoords);
    }

    private static void draw(NuclearBoardContent.Device device, NuclearInstrumentation state, Motion motion, boolean test, boolean flash) {
        var mesh = model(device);
        mesh.getPart("main").draw();
        for (Control control : Control.values()) {
            if (control.wing() && motion != null) continue;
            var part = mesh.getPart(control.part());
            if (part == null) continue;
            if (motion != null && control.toggle()) motion.toggles[control == Control.FUEL ? 0 : 1].rotate(part, -26, 26, 0, 0, 1);
            else if (motion != null && motion.pressed == control.ordinal()) motion.push.slide(part, .024f, 0, 0);
            else part.draw();
        }
        for (var lamp : Lamp.values()) {
            var part = mesh.getPart(lamp.part());
            boolean blinking = state.sandboxIntensity() > 0 && state.sandboxProgress() < 100 && lamp == Lamp.SANDBOX;
            if (part != null) Led.draw(part, test || (blinking ? flash : lit(lamp, state)));
        }
        if (device.board() || device == NuclearBoardContent.Device.POWER) {
            if (state.available() && motion != null) {
                for (var gauge : Gauge.values()) {
                    var part = mesh.getPart(gauge.part());
                    if (part != null) motion.needles.get(gauge).rotate(part, -96, 96, 1, 0, 0);
                }
            }
        }
        if (state.available() && motion != null && (device.board() || device == NuclearBoardContent.Device.RODS)) {
            float travel = (float) BoardLayout.ROD_TRAVEL / 16;
            for (int bank = 0; bank <= BoardLayout.MASTER; bank++) {
                var part = mesh.getPart("rod_" + bank);
                if (part == null) continue;
                GL11.glPushMatrix();
                GL11.glTranslatef(0, travel / 2, 0);
                motion.rods[bank].slide(part, 0, -travel, 0);
                GL11.glPopMatrix();
            }
        }
        if (motion == null) return;
        if (device.board()) {
            drawBoardDisplays(state);
        } else if (device == NuclearBoardContent.Device.MONITOR) {
            String mode = !state.available() ? "OFFLINE" : switch (state.mode()) {
                case NORMAL_SHUTDOWN -> "STOPPING";
                case EMERGENCY_SHUTDOWN -> "AZ-5 TRIP";
                case WAITING_FOR_FUEL -> "NEEDS FUEL";
                case WAITING_FOR_OUTPUT -> "SPENT FULL";
                case WAITING_FOR_WATER -> "NEEDS WATER";
                default -> state.mode().name();
            };
            panelText(2.70, 11.9, 3.65, mode, .009f, 0xacecb4);
            if (state.available()) {
                panelText(2.70, 9.45, 3.65, "HEAT " + state.generation().thermalPercent() + "%", .009f, 0xacecb4);
                panelText(2.70, 7.15, 3.65, "WATER " + state.water() + "%", .009f, 0xacecb4);
            }
        } else if (!state.available() && (device == NuclearBoardContent.Device.RODS || device == NuclearBoardContent.Device.POWER)) {
            panelText(2.25, 7, 4.1, "OFFLINE", .012f, 0xffc37f);
        }
    }

    private static void drawBoardDisplays(NuclearInstrumentation state) {
        double operations = BoardLayout.OPERATIONS_DISPLAY - 6.05;
        double supplies = BoardLayout.SUPPLIES_DISPLAY - 6.05;
        int teal = 0x98ead8, amber = 0xffc785, red = 0xff9184;
        boolean tripped = state.failed() || state.has(NuclearInstrumentation.EMERGENCY);
        String mode = !state.available() ? "NO LINK" : state.failed() ? "FAILED" : switch (state.mode()) {
            case MANUAL -> "MAN RUN";
            case AUTOMATIC -> "AUTO RUN";
            case STANDBY -> "READY";
            case EMERGENCY_SHUTDOWN -> state.trip() == NuclearOperation.Trip.EMERGENCY_BUTTON ? "AZ-5 LATCH" : "TRIPPED";
            case FAULTED -> "FAULT";
            case COOLDOWN, NORMAL_SHUTDOWN -> "COOLDOWN";
            case WAITING_FOR_FUEL -> "NEED FUEL";
            case WAITING_FOR_OUTPUT -> "SPENT FULL";
            case WAITING_FOR_WATER -> "NEED WATER";
            case OFF -> "STOPPED";
        };
        boardText(22.48, operations, mode, tripped ? red : state.available() ? teal : amber);
        if (!state.available()) return;
        String electrical = state.generation().electric() < 0 ? "ELEC --" : "ELEC " + Meters.watts(state.generation().electric());
        boardText(20.48, operations, electrical, teal);
        double remaining = state.fuel().remainingFraction(state.charge());
        String fuel = state.charge() > 0 ? "G" + state.grade() + " FUEL " + Math.round(100 * remaining) + "%"
            : state.grade() > 0 ? "G" + state.grade() + " QUEUED" : "NO FUEL";
        boardText(22.48, supplies, fuel, state.grade() > 0 ? teal : amber);
        String supply = state.fuel().pending() || !state.has(NuclearInstrumentation.WASTE_ROOM) ? "SPENT FULL"
            : "WATER " + state.water() + "%";
        boardText(20.48, supplies, supply, state.has(NuclearInstrumentation.WASTE_ROOM)
            && state.has(NuclearInstrumentation.WATER_READY) ? teal : amber);
    }

    private static void boardText(double y, double z, String text, int color) {
        int width = Minecraft.getInstance().font.width(text);
        float scale = Math.min(.014f, 12f / (16 * Math.max(1, width)));
        panelText(BoardLayout.DISPLAY_FRONT - .045, y, z, text, scale, color);
    }

    private static void drawConsoleWings(NuclearInstrumentation state, NuclearEquipmentLinks.Reading load) {
        double power = BoardLayout.POWER_WING - 6.2;
        double fluids = BoardLayout.SERVICES_WING - 6.2;
        int green = 0x98ead8, amber = 0xffc785;
        if (!state.available()) {
            boardText(27.7, power, "NO LINK", amber);
            boardText(27.7, fluids, "NO TELEMETRY", amber);
            return;
        }
        var generation = state.generation();
        boolean meteredLoad = load.status() == NuclearEquipmentLinks.Status.READY
            || load.status() == NuclearEquipmentLinks.Status.EXTERNAL;
        boardText(27.7, power, "REQ " + Meters.watts(generation.requestedThermal()), amber);
        boardText(25.4, power, "HEAT " + Meters.watts(generation.actualThermal()), amber);
        boardText(23.1, power, "NET " + (generation.netAvailable() ? Meters.watts(generation.net()) : "--"), green);
        boardText(20.8, power, "LOAD " + (meteredLoad ? Meters.watts(load.watts()) : "--"), green);
        boardText(27.7, fluids, "WATER " + state.water() + "%", state.has(NuclearInstrumentation.WATER_READY) ? green : amber);
        boardText(25.4, fluids, "IN " + state.coolant() + "g/s", green);
        boardText(23.1, fluids, "OUT " + (state.has(NuclearInstrumentation.STEAM_FLOWING) ? "FLOW" : "IDLE"), green);
        boardText(20.8, fluids, state.sandboxProgress() > 0 ? "EVENT " + state.sandboxProgress() + "%"
            : "ALARMS " + Integer.bitCount(state.alarms()), state.sandboxProgress() > 0 || state.alarms() != 0 ? amber : green);
    }

    private static void drawWingControls(Obj3D mesh, State state) {
        for (var control : NuclearConsoleWings.CONTROLS) {
            var part = mesh.getPart(control.part());
            if (part == null) continue;
            var indicator = NuclearConsoleWings.indicator(control, state.readings, state.equipment, state.fluid, state.hasModule);
            if (!indicator.enabled() && !indicator.selected()) GL11.glColor3f(.73f, .76f, .77f);
            if (state.motion.pressed == control.ordinal()) state.motion.push.slide(part, .024f, 0, 0);
            else part.draw();
            UtilsClient.glDefaultColor();
            Led.draw(mesh.getPart(control.lamp()), state.test || indicator.selected()
                || state.motion.pressed == control.ordinal() && state.motion.duration > 0);
        }
    }

    private static void drawWingSettings(State state) {
        String water = wingSetting(state, NuclearEquipmentLinks.Role.INLET);
        String steam = wingSetting(state, NuclearEquipmentLinks.Role.OUTLET);
        String pump = wingSetting(state, NuclearEquipmentLinks.Role.PUMP);
        String turbine = wingSetting(state, NuclearEquipmentLinks.Role.TURBINE);
        String load = wingSetting(state, NuclearEquipmentLinks.Role.LOAD);
        wingStrip(BoardLayout.POWER_WING, "W " + water + "   S " + steam);
        wingStrip(BoardLayout.SERVICES_WING, "P " + pump + "  T " + turbine + "  L " + load);
    }

    private static String wingSetting(State state, NuclearEquipmentLinks.Role role) {
        if (state.hasModule && NuclearEquipmentLinks.valveRole(role)) {
            var valve = state.fluid.valve(role == NuclearEquipmentLinks.Role.INLET ? 0 : 1);
            return valve.connected() ? valve.requested() + "/" + valve.actual() : "--";
        }
        var reading = state.equipment.get(role.ordinal());
        return reading.status() == NuclearEquipmentLinks.Status.READY || reading.status() == NuclearEquipmentLinks.Status.EXTERNAL
            ? reading.requested() + "/" + reading.actual() : "--";
    }

    private static void wingStrip(double center, String line) {
        int width = Minecraft.getInstance().font.width(line);
        float scale = Math.min(.0052f, 13.7f / (16 * width));
        panelText(1.36, 3.51, center - width * scale * 8, line, scale, 0xa8ded5);
    }

    private static void panelText(double x, double y, double z, String text, float scale, int color) {
        GL11.glPushMatrix();
        GL11.glTranslatef((float) (x / 16 - .5), (float) (y / 16 - .5), (float) (z / 16 - .5));
        GL11.glRotatef(-90, 0, 1, 0);
        GL11.glScalef(scale, -scale, scale);
        GlFrame.current().text(text, 0, 0, 0xff000000 | color);
        GL11.glPopMatrix();
    }

    private static boolean lit(Lamp lamp, NuclearInstrumentation state) {
        if (!state.available()) return false;
        boolean moving = state.positions() != state.targets();
        return switch (lamp) {
            case AUTO -> state.selected() == NuclearOperation.Mode.AUTOMATIC;
            case STATE -> state.mode() == NuclearOperation.Mode.AUTOMATIC || state.mode() == NuclearOperation.Mode.MANUAL;
            case LINK -> true;
            case MOVING -> moving;
            case STATIONARY -> !moving;
            case COOLDOWN -> state.mode() == NuclearOperation.Mode.COOLDOWN || state.mode() == NuclearOperation.Mode.NORMAL_SHUTDOWN;
            case WATER -> state.has(NuclearInstrumentation.WATER_READY);
            case STEAM -> state.has(NuclearInstrumentation.STEAM_FLOWING);
            case FUEL -> state.has(NuclearInstrumentation.FUEL_PRESENT) || state.charge() > 0;
            case WASTE -> state.has(NuclearInstrumentation.WASTE_ROOM) && !state.fuel().pending();
            case EMERGENCY -> state.has(NuclearInstrumentation.EMERGENCY);
            case CRITICAL -> (state.alarms() & NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL)) != 0;
            case FAULT -> (state.alarms() & NuclearOperation.bit(NuclearOperation.Alarm.FAULT)) != 0;
            case SANDBOX -> state.sandboxIntensity() > 0 || state.sandboxProgress() > 0;
            case RESET_READY -> state.has(NuclearInstrumentation.CAN_RESET);
        };
    }

    private static double gaugeValue(Gauge gauge, NuclearInstrumentation state) {
        return switch (gauge) {
            case OUTPUT -> state.generation().thermalPercent() / 100.0;
            case DEMAND -> state.generation().ratedThermal() == 0 ? 0
                : (double) state.generation().requestedThermal() / state.generation().ratedThermal();
            case PRESSURE -> state.pressure() / 1500.0;
            case STEAM -> state.steam() / 4000.0;
        };
    }

    @Override
    public AABB getRenderBoundingBox(NuclearBoardEntity entity) {
        return entity.root() ? NuclearBoardGeometry.bounds(entity.getBlockPos(), entity.front(), entity.device())
            : new AABB(entity.getBlockPos());
    }

    public static void preview(net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent event) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)
            || !(mc.player.getMainHandItem().getItem() instanceof NuclearBoardItem kit) || !kit.device.board()
            || mc.player.isShiftKeyDown() && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof NuclearReactorBlock) return;
        var origin = hit.getBlockPos().relative(hit.getDirection());
        var front = Direction.fromIntMinecraftSide(mc.player.getDirection().getOpposite().get3DDataValue());
        boolean valid = true;
        for (int cell : NuclearBoardItem.cells(kit.device)) {
            var pos = NuclearBoardGeometry.at(origin, front, cell);
            valid &= mc.level.getBlockState(pos).isAir() && (!NuclearBoardGeometry.floor(cell) || NuclearBoardItem.supported(mc.level, pos));
        }
        int ghost = valid ? 0x88ffffff : 0x88ff6050;
        event.addCustomRenderer((state, collector, pose, level) -> {
            var camera = level.cameraRenderState.pos;
            pose.pushPose();
            pose.translate(origin.getX() - camera.x, origin.getY() - camera.y, origin.getZ() - camera.z);
            GlFrame frame = GlSubmit.open(pose);
            try {
                frame.ghost = ghost;
                GL11.glTranslatef(.5f, .5f, .5f);
                front.glRotateXnRef();
                draw(kit.device, NuclearInstrumentation.OFFLINE, null, false, false);
            } finally {
                GlFrame.close();
            }
            GlSubmit.submit(frame, pose, collector, LightCoordsUtil.FULL_BRIGHT);
            pose.popPose();
            return false;
        });
    }

    public static void tooltip(net.minecraft.client.gui.GuiGraphicsExtractor g, net.minecraft.client.DeltaTracker delta) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.screen() != null ||
            !(mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit)) return;
        var state = mc.level.getBlockState(hit.getBlockPos());
        if (!(state.getBlock() instanceof NuclearBoardBlock)) return;
        var control = NuclearBoardBlock.control(state, hit);
        if (control == null) return;
        var label = net.minecraft.network.chat.Component.translatable(
            "eln.nuclear.board.physical." + control.name().toLowerCase(java.util.Locale.ROOT));
        int x = (g.guiWidth() - mc.font.width(label)) / 2;
        g.text(mc.font, label, x, g.guiHeight() / 2 + 11, 0xffe8ded0, true);
    }
}
