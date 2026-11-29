package mods.eln.nuclear;

import java.io.DataInputStream;
import java.io.IOException;
import mods.eln.gl.GL11;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import mods.eln.node.transparent.TransparentNodeElementRender;
import mods.eln.node.transparent.TransparentNodeEntity;

/** Receives the rod former fields after the transparent-node header. */
public final class RodFormerRender extends TransparentNodeElementRender {
    private final RodFormerDescriptor machine;
    private final RodFormerAnimation animation = new RodFormerAnimation();
    private RodFormerDisplay display = RodFormerDisplay.INITIAL;

    public RodFormerRender(TransparentNodeEntity tile, TransparentNodeDescriptor descriptor) {
        super(tile, descriptor);
        machine = (RodFormerDescriptor) descriptor;
    }

    public RodFormerDisplay display() {
        return display;
    }

    @Override
    public void refresh(float dt) {
        super.refresh(dt);
        animation.refresh(dt, display());
    }

    @Override
    public void draw() {
        GL11.glPushMatrix();
        try {
            front.glRotateXnRef();
            machine.draw(animation, display());
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public void networkUnserialize(DataInputStream stream) {
        super.networkUnserialize(stream);
        try {
            display = RodFormerDisplay.read(stream);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
