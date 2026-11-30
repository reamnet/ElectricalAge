package mods.eln.cad.models;

import java.util.List;
import static mods.eln.cad.models.Mc.box;

/** Separate status cabinet; no external connectors. */
public final class NuclearAnnunciator {
    private NuclearAnnunciator() { }
    public static List<NodeModel> models() {
        NodeModel n = new NodeModel("nuclearannunciator", OilKit.PAINT_200V);
        n.part("main", List.of(box(2, 1, 1, 14, 15, 15, "paint"),
            box(1, 0, .5, 15, 2, 15.5, "darksteel"),
            box(1.2, 7, 2, 2.1, 13, 14, "castiron"),
            box(1, 4, 4, 2, 5, 12, "steel")));
        NuclearVisuals.indicators(n, 1);
        n.hitbox(1, 0, .5, 15, 2, 15.5).hitbox(2, 2, 1, 14, 15, 15).hitbox(.8, 7, 2, 2, 13, 14);
        return List.of(n);
    }
}
