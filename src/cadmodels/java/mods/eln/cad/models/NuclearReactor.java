package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;
import static mods.eln.cad.models.Mc.prism;
import static mods.eln.cad.models.Mc.tube;

/** Three-cell industrial housing in the reactor's front-centre frame. */
public final class NuclearReactor {
    private NuclearReactor() { }

    public static List<NodeModel> models() {
        List<Mesh> m = new ArrayList<>();
        m.add(box(1.3, 2, -14.9, 46.8, 45.5, 30.9, "paint"));
        for (int z : new int[]{-14, 18}) m.add(box(1.1, 0, z, 46.95, 2.3, z + 12, "castiron"));
        m.add(box(.35, 1.6, -15.7, 47.6, 4.2, 31.7, "darksteel"));
        m.add(box(.45, 43.7, -15.6, 47.5, 47.3, 31.6, "darksteel"));

        for (int x : new int[]{1, 44}) for (int z : new int[]{-15, 28}) {
            m.add(box(x - .25, 3.9, z - .33, x + 3.15, 44.3, z + 3.15, "steel"));
        }
        for (int z : new int[]{0, 16}) {
            m.add(box(.52, 4.1, z - .53, 1.41, 43.8, z + .53, "castiron"));
        }
        for (int y : new int[]{15, 31}) {
            m.add(box(.63, y, -14.9, 1.49, y + 1.1, 30.9, "darksteel"));
            m.add(box(2.7, y + .12, -15.47, 44.3, y + .96, -14.71, "darksteel"));
            m.add(box(2.7, y + .12, 30.71, 44.3, y + .96, 31.54, "darksteel"));
            m.add(box(46.55, y + .22, -14.2, 47.38, y + .77, 30.2, "darksteel"));
        }

        frontHatch(m, -8, "paint_blue", "FUEL RODS IN");
        frontHatch(m, 24, "paint_orange", "WASTE FUEL OUT");
        m.add(box(.33, 19, 2, 1.39, 28.8, 14, "castiron"));
        m.add(box(.25, 20.7, 3.5, .62, 27.1, 12.5, "darksteel"));
        m.add(box(.16, 22.25, 4.2, .32, 26.4, 11.8, "glass"));
        m.add(box(.28, 7.7, 1.7, 1.48, 12.3, 14.3, "castiron"));
        m.add(box(.20, 12.25, 2.5, .37, 12.87, 13.5, "brass"));

        for (int z : new int[]{-12, 4, 20}) frontVent(m, z);
        for (int x : new int[]{5, 19, 33}) {
            m.add(box(x, 18.1, -15.32, x + 9.7, 28.7, -14.78, "louvre"));
            m.add(box(x + .6, 18.2, 30.75, x + 10.4, 28.6, 31.38, "louvre"));
        }
        m.add(box(46.61, 4.6, -9, 47.45, 14.4, 25, "castiron"));
        m.add(box(46.62, 17, -9.1, 47.59, 29.8, 25.1, "darksteel"));
        for (int z = -8; z < 25; z += 3) m.add(box(47.42, 17.5, z, 47.83, 29.2, z + .65, "steel"));
        m.add(box(12, 46.9, -9.9, 41.1, 47.59, 25.5, "steel"));

        // The mouths end exactly on the established voxel port planes.
        m.add(tube('z', 24, 8, 2.35, 4.48, -15.88, -14.47, "steel", 16));
        m.add(tube('z', 24, 8, 2.52, 3.56, -16, -15.56, "paint_blue", 16));
        m.add(tube('y', 24, 8, 2.30, 4.48, 47.25, 47.72, "steel", 16));
        m.add(tube('y', 24, 8, 2.50, 3.58, 47.54, 48, "copper", 16));
        for (int x : new int[]{21, 27}) {
            for (int y : new int[]{5, 11}) m.add(prism('z', x, y, .49, -15.99, -14.70, "brass", 6));
            for (int z : new int[]{5, 11}) m.add(prism('y', x, z, .49, 47.30, 47.92, "brass", 6));
        }
        m.add(box(18.2, 12.75, -15.89, 29.8, 14.72, -14.82, "paint_blue"));
        m.add(box(13.2, 47.51, 1.1, 18.5, 47.89, 14.9, "castiron"));
        NuclearVisuals.label(m, "WATER IN", 'n', -15.94, 14.48, -24, .32);
        NuclearVisuals.label(m, "STEAM OUT", 'u', 47.94, 17.12, 8, .34);

        NodeModel model = new NodeModel("nuclearreactor", OilKit.PAINT_200V);
        model.part("main", m);
        for (int bank = 0; bank < 4; bank++) {
            double z = 5.1 + 1.6 * bank;
            model.part("rod_" + bank, List.of(box(.06, 25.7, z, .19, 26.15, z + 1, "paint_green")));
        }
        for (int hatch = 0; hatch < 2; hatch++) {
            double z = hatch == 0 ? -8 : 24;
            model.part("hatch_" + hatch, List.of(box(.01, 23.02, z - 2.10, .10, 23.75, z + 2.10, "steel")));
            model.origin("hatch_" + hatch, .05, 23.385, z);
        }
        model.part("emergency", List.of(box(.13, 13.22, 7.10, .79, 14.34, 8.9, "red").free("status lens")));
        NuclearVisuals.indicators(model, .24);
        return List.of(model);
    }

    private static void frontHatch(List<Mesh> m, double z, String accent, String label) {
        m.add(box(.25, 18.15, z - 5.95, 1.44, 29.05, z + 5.95, "castiron"));
        m.add(box(.13, 19.08, z - 4.92, .39, 26.65, z + 4.92, accent));
        m.add(box(.08, 22.72, z - 2.4, .20, 24.13, z + 2.4, "rubber"));
        for (double y : new double[]{19, 27.9}) for (double dz : new double[]{-5.25, 5.25}) {
            m.add(prism('x', y, z + dz, .34, .11, .49, "brass", 6));
        }
        NuclearVisuals.label(m, label, 'w', .16, 28.62, z, .19);
    }

    private static void frontVent(List<Mesh> m, int z) {
        m.add(box(.47, 33.7, z, 1.42, 42.1, z + 8.3, "castiron"));
        m.add(box(.23, 34.4, z + .5, .60, 41.4, z + 7.8, "louvre"));
        for (int y = 35; y <= 40; y++)
            m.add(box(.12, y, z + .8, .30, y + .22, z + 7.45, "darksteel"));
    }
}
