package mods.eln.nuclear;

import java.io.DataInputStream;
import java.io.IOException;
import mods.eln.node.transparent.TransparentNodeDescriptor;
import mods.eln.node.transparent.TransparentNodeElementRender;
import mods.eln.node.transparent.TransparentNodeEntity;

/** Receives the rod former fields after the transparent-node header. */
public final class RodFormerRender extends TransparentNodeElementRender {
    private RodFormerDisplay display = RodFormerDisplay.INITIAL;

    public RodFormerRender(TransparentNodeEntity tile, TransparentNodeDescriptor descriptor) {
        super(tile, descriptor);
    }

    public RodFormerDisplay display() {
        return display;
    }

    @Override
    public void draw() {
        // The native block model provides the temporary housing.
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
