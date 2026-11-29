package mods.eln.nuclear;

import mods.eln.cable.CableTerminals;
import mods.eln.node.transparent.TransparentNodeDescriptor;

/** The one-block powered rod former. */
public final class RodFormerDescriptor extends TransparentNodeDescriptor {
    public static final int ID = 8301;

    public RodFormerDescriptor(String name) {
        super(name, RodFormerElement.class, null);
        cableTerminals = CableTerminals.FLANKS;
    }
}
