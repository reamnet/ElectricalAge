package mods.eln.client.render;

import mods.eln.cable.CableTerminals;
import mods.eln.client.RouteClient;
import mods.eln.misc.Direction;
import mods.eln.node.voxel.KitSupply;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;

/** Highlights the native route endpoint or the aimed machine terminal even before a route is placed. */
public final class ConnectionPorts {
    private ConnectionPorts() {}

    public static void onExtract(ExtractBlockOutlineRenderStateEvent event) {
        var kit = KitSupply.held(Minecraft.getInstance().player);
        if (kit == null || kit.pipe() || kit.track()) return;
        var hit = event.getHitResult();
        var face = hit.getDirection();
        var at = hit.getBlockPos();
        var end = RouteClient.endFor(hit, kit.tier());
        Vec3 point;
        if (end.port() && end.at() != null) {
            var pin = end.at();
            point = new Vec3(pin.x() / 16.0, pin.y() / 16.0, pin.z() / 16.0);
        } else {
            float height = CableTerminals.heightAt(event.getLevel().getBlockEntity(at), Direction.fromEnumFacing(face));
            if (height <= 0) return;
            point = new Vec3(at.getX() + .5 + face.getStepX() * .508, at.getY() + height / 16,
                at.getZ() + .5 + face.getStepZ() * .508);
        }
        event.addCustomRenderer((s, collector, pose, level) -> {
            Vec3 camera = level.cameraRenderState.pos;
            pose.pushPose();
            pose.translate(point.x - camera.x, point.y - camera.y, point.z - camera.z);
            collector.submitShapeOutline(pose, Shapes.box(-.09, -.09, -.09, .09, .09, .09),
                VoxelOutline.lines(), 0xff40e2ff, 3, false);
            pose.popPose();
            return false;
        });
    }
}
