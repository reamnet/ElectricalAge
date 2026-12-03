package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;

/** Separate status cabinet; no external connectors. */
public final class NuclearAnnunciator {
    private NuclearAnnunciator() { }
    public static List<NodeModel> models() {
        NodeModel n = new NodeModel("nuclearannunciator", OilKit.PAINT_200V);
        List<Mesh> main = new ArrayList<>(List.of(
            box(2, 1, 1, 14, 14.6, 15, "paint"),
            box(1, 0, .5, 15, 2, 15.5, "darksteel"),
            box(1.72, 13.33, .64, 14.48, 15.12, 15.37, "steel"),
            box(1.2, 7, 2, 2.1, 13, 14, "castiron"),
            box(.86, 8.68, 2.23, 1.6, 10.97, 13.79, "darksteel"),
            box(.72, 11.3, 2.58, 1.42, 12.59, 13.36, "rubber"),
            box(1, 4.1, 4, 2.14, 5.4, 12, "steel"),
            box(1.63, 2.32, 3.17, 2.23, 3.71, 12.83, "louvre")));
        NuclearVisuals.label(main, "STATUS", 'w', .67, 12.37, 8, .18);
        n.part("main", main);
        NuclearVisuals.indicators(n, 1);
        n.hitbox(1, 0, .5, 15, 2, 15.5).hitbox(2, 2, 1, 14, 15, 15).hitbox(.8, 7, 2, 2, 13, 14);
        return List.of(n);
    }
}
