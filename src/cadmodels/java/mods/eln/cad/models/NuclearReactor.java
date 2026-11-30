package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;
import static mods.eln.cad.models.Mc.prism;

/** Three-cell industrial housing, authored from the front-centre owner cell. */
public final class NuclearReactor {
    private NuclearReactor() { }
    public static List<NodeModel> models() {
        List<Mesh> m = new ArrayList<>();
        m.add(box(1, 1, -15, 47, 46, 31, "paint"));
        m.add(box(0.5, 0, -15.5, 47.5, 2, 31.5, "darksteel"));
        m.add(box(0.5, 44, -15.5, 47.5, 47, 31.5, "darksteel"));
        // Raised ribs and recessed access covers give the shell a structural scale.
        for (int z : new int[]{-14, 0, 16, 29})
            m.add(box(.5, 2, z, 1.2, 44, z + 1, "steel"));
        for (int y : new int[]{15, 31})
            m.add(box(.4, y, -13.8, 1.3, y + 1, 29.8, "darksteel"));
        // Side and rear framing leaves the two pipe face envelopes unobstructed.
        for (int x : new int[]{4, 16, 32, 42}) {
            m.add(box(x, 2, -15.4, x + 1, 44, -14.8, "steel"));
            m.add(box(x, 2, 30.8, x + 1, 44, 31.4, "steel"));
        }
        for (int z : new int[]{-12, 2, 17, 28})
            m.add(box(46.8, 2, z, 47.4, 44, z + 1, "steel"));
        for (int y : new int[]{15, 31}) {
            m.add(box(3, y, -15.5, 44, y + 1, -14.7, "darksteel"));
            m.add(box(3, y, 30.7, 44, y + 1, 31.5, "darksteel"));
            m.add(box(46.7, y, -13, 47.5, y + 1, 30, "darksteel"));
        }
        m.add(box(.3, 19, 3, 1.1, 28, 13, "castiron"));
        m.add(box(.1, 21, 5, .3, 26, 11, "steel"));
        // Native pipe face centres: intake (24,8,-16), outlet (24,48,8).
        m.add(prism('z', 24, 8, 4, -16, -14.5, "steel", 12));
        m.add(prism('y', 24, 8, 4, 46, 48, "steel", 12));
        NodeModel n = new NodeModel("nuclearreactor", OilKit.PAINT_200V);
        n.part("main", m);
        NuclearVisuals.indicators(n, .5);
        return List.of(n);
    }
}
