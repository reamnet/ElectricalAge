package mods.eln.nuclear;

import java.io.DataInputStream;
import java.io.IOException;
import mods.eln.gl.GL11;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import mods.eln.node.transparent.TransparentNodeElementRender;
import mods.eln.node.transparent.TransparentNodeEntity;

/** Client-side rotation and display state from the server publication. */
public final class CentrifugeRender extends TransparentNodeElementRender {
    private final CentrifugeDescriptor machine;
    public double paid, watts;
    public boolean enabled;
    private float angle;
    public CentrifugeRender(TransparentNodeEntity tile, TransparentNodeDescriptor descriptor) {
        super(tile, descriptor); machine = (CentrifugeDescriptor) descriptor;
    }
    @Override public void networkUnserialize(DataInputStream stream) {
        super.networkUnserialize(stream);
        try { paid = stream.readDouble(); watts = stream.readDouble(); enabled = stream.readBoolean(); }
        catch (IOException e) { throw new IllegalStateException(e); }
    }
    @Override public void refresh(float dt) {
        super.refresh(dt);
        if (enabled && watts > 0 && Float.isFinite(dt) && dt > 0) angle = (angle + Math.min(dt, .25f) * 120) % 360;
    }
    @Override public void draw() {
        GL11.glPushMatrix();
        try { front.glRotateXnRef(); machine.draw(angle, enabled, enabled && watts > 0); } finally { GL11.glPopMatrix(); }
    }
}
