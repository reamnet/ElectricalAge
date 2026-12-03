package mods.eln.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.anim.Led;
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
        Mesh mesh;
        NuclearPanelAnimation animation;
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

        void draw(NuclearDisplayState display, boolean linked, NuclearPanelAnimation animation) {
            main.draw();
            if (animation != null) {
                animation.draw(start, stop);
                Led.draw(link, linked);
                return;
            }
            for (var entry : lights.entrySet()) Led.draw(entry.getValue(), entry.getKey() == display);
        }
    }

    private final Mesh reactor, console, annunciator;
    private final WeakHashMap<NuclearPanelEntity, Motion> motions = new WeakHashMap<>();

    public NuclearDeviceRenderer(boolean housing) {
        reactor = housing ? Mesh.load("nuclearreactor", false) : null;
        console = housing ? null : Mesh.load("nuclearcontrolpanel", true);
        annunciator = housing ? null : Mesh.load("nuclearannunciator", false);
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
        state.linked = false;
        if (entity instanceof NuclearReactorController owner) {
            state.display = owner.display();
            state.mesh = reactor;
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
            state.mesh.draw(state.display, state.linked, state.animation);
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
