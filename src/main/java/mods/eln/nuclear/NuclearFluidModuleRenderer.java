package mods.eln.nuclear;

import com.mojang.blaze3d.vertex.PoseStack;
import mods.eln.gl.GlFrame;
import mods.eln.client.render.GlSubmit;
import mods.eln.gl.GL11;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

public final class NuclearFluidModuleRenderer implements BlockEntityRenderer<NuclearFluidModule, NuclearFluidModuleRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        float rotation;
        NuclearFluidModule.Readings readings;
    }

    @Override public State createRenderState() { return new State(); }

    @Override
    public void extractRenderState(NuclearFluidModule module, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(module, state, partialTick, camera, breakProgress);
        state.rotation = -module.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot();
        state.readings = module.readings();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        GlFrame frame = GlSubmit.openBlock(pose);
        try {
            GL11.glTranslatef(.5f, .5f, .5f);
            GL11.glRotatef(state.rotation, 0, 1, 0);
            text(-.265f, .37f, "WATER IN", .0058f, 0xff85cdff);
            text(.06f, .37f, "STEAM OUT", .0058f, 0xffffa966);
            for (int i = 0; i < 2; i++) {
                var valve = state.readings.valve(i);
                float x = -.317f + .39f * i;
                text(x, .245f, valve.connected() ? valve.gramsPerSecond() + " g/s" : "— g/s", .0055f, 0xffb1f2c6);
                text(x, .123f, (valve.available() ? valve.actual() + "%" : "—") + " POS", .006f, 0xffe4ecda);
                text(x + .068f, .065f, "−", .006f, 0xffd8e1d4);
                text(x + .17f, .065f, "+", .006f, 0xffd8e1d4);
                int lamp = !valve.adjustable() ? 0xffffbc55 : valve.actual() > 0 ? 0xff69ff91 : 0xffff6657;
                text(x + .21f, -.012f, "●", .009f, lamp);
                text(x + .012f, -.31f, valve.open() ? "OPEN" : "CLOSED", .0055f, 0xffd8e1d4);
            }
            text(-.138f, -.405f, state.readings.remote() ? "REMOTE" : "LOCAL", .0065f, 0xfff1cd8d);
        } finally {
            GlFrame.close();
        }
        GlSubmit.submit(frame, pose, collector, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void text(float x, float y, String value, float scale, int color) {
        GL11.glPushMatrix();
        GL11.glTranslatef(x, y, .377f);
        GL11.glScalef(scale, -scale, scale);
        GlFrame.current().text(value, 0, 0, color);
        GL11.glPopMatrix();
    }
}
