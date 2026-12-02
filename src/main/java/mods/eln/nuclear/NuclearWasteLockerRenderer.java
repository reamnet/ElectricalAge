package mods.eln.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.client.render.GlSubmit;
import mods.eln.gl.GL11;
import mods.eln.gl.GlFrame;
import mods.eln.misc.Direction;
import mods.eln.misc.Obj3D.Obj3DPart;
import mods.eln.misc.UtilsClient;
import mods.eln.nuclear.hazard.NuclearWasteLockerBlock;
import mods.eln.nuclear.hazard.NuclearWasteLockerEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

public final class NuclearWasteLockerRenderer
    implements BlockEntityRenderer<NuclearWasteLockerEntity, NuclearWasteLockerRenderer.State> {

    private final Obj3DPart main = Objects.requireNonNull(NuclearGeometry.model("nuclearwastelocker").getPart("main"));

    public static final class State extends BlockEntityRenderState {
        Direction front;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(NuclearWasteLockerEntity entity, State state, float partialTicks, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTicks, cameraPos, breakProgress);
        state.front = NuclearWasteLockerBlock.front(entity.getBlockState());
        var level = entity.getLevel();
        if (level != null) {
            var exposed = entity.getBlockPos().relative(state.front.toEnumFacing());
            state.lightCoords = LightCoordsUtil.max(state.lightCoords, LightCoordsUtil.getLightCoords(level, exposed));
        }
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        GlFrame frame = GlSubmit.openBlock(poseStack);
        try {
            GL11.glTranslatef(.5f, .5f, .5f);
            state.front.glRotateXnRef();
            UtilsClient.glDefaultColor();
            main.draw();
        } finally {
            GlFrame.close();
        }
        GlSubmit.submit(frame, poseStack, collector, state.lightCoords);
    }
}
