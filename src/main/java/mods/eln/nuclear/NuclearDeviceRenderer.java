package mods.eln.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.anim.Led;
import mods.eln.anim.Travel;
import mods.eln.client.FrameTime;
import mods.eln.client.render.GlSubmit;
import mods.eln.gl.GL11;
import mods.eln.gl.GlFrame;
import mods.eln.misc.Direction;
import mods.eln.misc.Obj3D.Obj3DPart;
import mods.eln.misc.UtilsClient;
import mods.eln.nuclear.NuclearReactorControls.Action;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public final class NuclearDeviceRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, NuclearDeviceRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Direction front;
        NuclearDisplayState display;
        boolean linked;
        int damage;
        boolean breached;
        Mesh mesh;
        NuclearPanelAnimation animation;
        ReactorMotion reactorMotion;
    }

    private static final class Motion {
        final NuclearPanelAnimation animation = new NuclearPanelAnimation();
        long previous;

        void update(NuclearPanelEntity panel) {
            long now = System.nanoTime();
            float dt = previous == 0 ? 0 : (now - previous) / 1_000_000_000f;
            previous = now;
            animation.refresh(dt, panel.pressed(Action.START, now), panel.pressed(Action.STOP, now));
        }
    }

    private static final class ReactorMotion {
        final Travel[] rods = new Travel[4];
        final Travel[] hatches = { Travel.smooth(.12), Travel.smooth(.12) };

        ReactorMotion() {
            for (int i = 0; i < rods.length; i++) rods[i] = Travel.smooth(.15).set(1);
        }

        void update(NuclearReactorController owner) {
            var telemetry = owner.instruments();
            for (int bank = 0; bank < rods.length; bank++) {
                rods[bank].target(telemetry.available() ? telemetry.position(bank) / 100.0 : 1)
                    .step(FrameTime.get());
            }
            for (int slot = 0; slot < hatches.length; slot++) {
                hatches[slot].to(owner.hatchInUse(slot)).step(FrameTime.get());
            }
        }
    }

    private record Mesh(Obj3DPart main, Obj3DPart start, Obj3DPart stop, Obj3DPart link,
                        Map<NuclearDisplayState, Obj3DPart> lights) {
        static Mesh load(String key, boolean console) {
            var model = NuclearGeometry.model(key);
            java.util.function.Function<String, Obj3DPart> part =
                name -> Objects.requireNonNull(model.getPart(name), key + "/" + name);
            if (console)
                return new Mesh(part.apply("main"), part.apply("start"), part.apply("stop"), part.apply("led_link"), Map.of());
            var lights = new EnumMap<NuclearDisplayState, Obj3DPart>(NuclearDisplayState.class);
            lights.put(NuclearDisplayState.RUNNING, part.apply("led_run"));
            lights.put(NuclearDisplayState.COOLDOWN, part.apply("led_cool"));
            lights.put(NuclearDisplayState.FAULT, part.apply("led_fault"));
            lights.put(NuclearDisplayState.UNAVAILABLE, part.apply("led_unavailable"));
            lights.put(NuclearDisplayState.READY, part.apply("led_ready"));
            lights.put(NuclearDisplayState.BLOCKED, part.apply("led_blocked"));
            lights.put(NuclearDisplayState.OFF, part.apply("led_idle"));
            lights.put(NuclearDisplayState.STOPPING, part.apply("led_stop"));
            lights.put(NuclearDisplayState.UNFORMED, part.apply("led_unformed"));
            return new Mesh(part.apply("main"), null, null, null, lights);
        }

        void draw(NuclearDisplayState display, boolean linked, NuclearPanelAnimation animation, int damage) {
            float wear = damage / (float) NuclearReactorWork.MAX_DAMAGE;
            if (damage > 0) GL11.glColor3f(1 - .47f * wear, 1 - .76f * wear, 1 - .84f * wear);
            main.draw();
            if (damage > 0) UtilsClient.glDefaultColor();
            if (animation != null) {
                animation.draw(start, stop);
                Led.draw(link, linked);
                return;
            }
            var lit = display == NuclearDisplayState.EMERGENCY ? NuclearDisplayState.FAULT : display;
            for (var entry : lights.entrySet()) Led.draw(entry.getValue(), entry.getKey() == lit);
        }
    }

    private final Mesh reactor, console, annunciator;
    private final Obj3DPart[] indicators = new Obj3DPart[4];
    private final Obj3DPart emergency;
    private final Obj3DPart[] handles = new Obj3DPart[2];
    private final WeakHashMap<NuclearReactorController, ReactorMotion> reactorMotions = new WeakHashMap<>();
    private final WeakHashMap<NuclearPanelEntity, Motion> motions = new WeakHashMap<>();

    public NuclearDeviceRenderer(boolean housing) {
        reactor = housing ? Mesh.load("nuclearreactor", false) : null;
        console = housing ? null : Mesh.load("nuclearcontrolpanel", true);
        annunciator = housing ? null : Mesh.load("nuclearannunciator", false);
        var hull = housing ? NuclearGeometry.model("nuclearreactor") : null;
        if (hull != null) {
            for (int i = 0; i < indicators.length; i++) indicators[i] = hull.getPart("rod_" + i);
            for (int i = 0; i < handles.length; i++) handles[i] = hull.getPart("hatch_" + i);
        }
        emergency = hull == null ? null : hull.getPart("emergency");
    }

    @Override
    public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(T entity, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTicks, cameraPosition, breakProgress);
        state.front = NuclearGeometry.front(entity.getBlockState());
        var level = entity.getLevel();
        if (level != null) {
            var exposed = entity.getBlockPos().relative(state.front.toEnumFacing());
            state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(level, exposed));
        }
        state.animation = null;
        state.reactorMotion = null;
        state.linked = false;
        state.damage = 0;
        state.breached = false;
        if (entity instanceof NuclearReactorController owner) {
            state.display = owner.display();
            state.damage = owner.status().damage();
            state.breached = owner.breachedHousing();
            var sandbox = owner.instruments();
            int progress = sandbox.sandboxProgress();
            if (sandbox.sandboxIntensity() > 0 && sandbox.has(NuclearInstrumentation.SANDBOX_ENABLED) && level != null) {
                int period = progress >= 85 ? 4 : progress >= 65 ? 8 : progress >= 35 ? 16 : 30;
                if (level.getGameTime() % period < period / 2)
                    state.display = progress >= 65 ? NuclearDisplayState.FAULT : NuclearDisplayState.BLOCKED;
            }
            state.mesh = reactor;
            state.reactorMotion = reactorMotions.computeIfAbsent(owner, ignored -> new ReactorMotion());
            state.reactorMotion.update(owner);
        } else if (entity instanceof NuclearPanelEntity panel) {
            state.display = panel.display();
            state.linked = panel.link() == NuclearPanelEntity.Link.LINKED;
            state.mesh = panel.console() ? console : annunciator;
            if (panel.console()) {
                var motion = motions.computeIfAbsent(panel, ignored -> new Motion());
                motion.update(panel);
                state.animation = motion.animation;
            }
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        GlFrame frame = GlSubmit.openBlock(poseStack);
        try {
            GL11.glTranslatef(.5f, .5f, .5f);
            state.front.glRotateXnRef();
            UtilsClient.glDefaultColor();
            if (state.breached) {
                GL11.glTranslatef(0, -.1667f, 0);
                GL11.glScalef(1, .6667f, 1);
            }
            state.mesh.draw(state.display, state.linked, state.animation, state.damage);
            if (state.reactorMotion != null) {
                for (int bank = 0; bank < indicators.length; bank++) {
                    state.reactorMotion.rods[bank].slide(indicators[bank], 0, -.185f, 0);
                }
                for (int slot = 0; slot < handles.length; slot++) {
                    state.reactorMotion.hatches[slot].rotate(handles[slot], 0, slot == 0 ? -27 : 27, 1, 0, 0);
                }
                Led.draw(emergency, state.display == NuclearDisplayState.EMERGENCY);
            }
        } finally {
            GlFrame.close();
        }
        GlSubmit.submit(frame, poseStack, collector, state.lightCoords);
    }

    @Override
    public AABB getRenderBoundingBox(T entity) {
        return entity instanceof NuclearReactorController owner ? NuclearGeometry.bounds(owner.footprint()) : new AABB(entity.getBlockPos());
    }
}
