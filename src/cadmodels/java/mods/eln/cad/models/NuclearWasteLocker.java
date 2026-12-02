package mods.eln.cad.models;

import java.util.List;
import static mods.eln.cad.models.Mc.box;

/** Closed one-cell storage cabinet, with an XN-facing fixed latch. */
public final class NuclearWasteLocker {
    private NuclearWasteLocker() { }
    public static List<NodeModel> models() {
        NodeModel n = new NodeModel("nuclearwastelocker", OilKit.PAINT_200V);
        n.part("main", List.of(
            box(1, 0, 1, 15, 2, 15, "darksteel"),
            box(1, 2, 1, 15, 15, 15, "paint"),
            box(.8, 3, 2, 1.2, 14, 14, "steel"),
            box(.6, 3.5, 2.5, .9, 13.5, 13.5, "castiron"),
            box(.5, 6.5, 6.5, .7, 9.5, 9.5, "brass")
        ));
        n.hitbox(1, 0, 1, 15, 2, 15).hitbox(1, 2, 1, 15, 15, 15);
        return List.of(n);
    }
}
