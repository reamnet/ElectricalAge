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

import java.util.Objects;
import java.util.WeakHashMap;

public final class NuclearDeviceRenderer<T extends BlockEntity> implements BlockEntityRenderer<T, NuclearDeviceRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        Direction front;
        NuclearReactorStatus status;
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
                        Obj3DPart run, Obj3DPart cool, Obj3DPart fault, Obj3DPart unavailable) {
        static Mesh load(String key, boolean console) {
            var model = NuclearGeometry.model(key);
            java.util.function.Function<String, Obj3DPart> part =
                name -> Objects.requireNonNull(model.getPart(name), key + "/" + name);
            return console
                ? new Mesh(part.apply("main"), part.apply("start"), part.apply("stop"), part.apply("led_link"), null, null, null, null)
                : new Mesh(part.apply("main"), null, null, null, part.apply("led_run"), part.apply("led_cool"),
                    part.apply("led_fault"), part.apply("led_unavailable"));
        }

        void draw(NuclearReactorStatus status, NuclearPanelAnimation animation) {
            main.draw();
            boolean available = status.formed() && status.available();
            if (animation != null) {
                animation.draw(start, stop);
                Led.draw(link, available);
                return;
            }
            var state = status.state();
            Led.draw(run, available && state == NuclearReactorState.RUNNING);
            Led.draw(cool, available && state == NuclearReactorState.COOLDOWN);
            Led.draw(fault, available && (state == NuclearReactorState.DAMAGED || state == NuclearReactorState.FAILED));
            Led.draw(unavailable, !available);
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
        if (entity instanceof NuclearReactorController owner) {
            state.status = owner.status();
            state.mesh = reactor;
        } else if (entity instanceof NuclearPanelEntity panel) {
            state.status = panel.status();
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
            state.mesh.draw(state.status, state.animation);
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
