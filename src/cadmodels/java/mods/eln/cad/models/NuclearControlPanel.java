package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;

/** Floor-standing linked console, with independently travelling push buttons. */
public final class NuclearControlPanel {
    private NuclearControlPanel() { }
    public static List<NodeModel> models() {
        NodeModel n = new NodeModel("nuclearcontrolpanel", OilKit.PAINT_200V);
        List<Mesh> main = new ArrayList<>(List.of(
            box(2, 1, 2, 15, 14.67, 14, "paint"),
            box(1, 0, 1, 15.5, 2, 15, "darksteel"),
            box(1.2, 4, 3, 2.1, 12.9, 13, "castiron"),
            box(1.67, 12.74, 1.45, 14.3, 15.32, 14.6, "steel"),
            box(.59, 11.59, 4.3, 1.45, 12.59, 11.76, "darksteel"),
            box(1.01, 10.26, 6.9, 1.34, 11.24, 9.1, "rubber"),
            box(.89, 3.66, 3.38, 1.45, 4.94, 12.64, "steel"),
            box(1.66, 2.15, 3.41, 2.24, 3.35, 12.63, "louvre")));
        for (double z : new double[]{3.45, 12.02})
            main.add(box(.82, 5.1, z, 1.27, 10.15, z + .43, "steel"));
        NuclearVisuals.label(main, "CONTROL", 'w', .50, 12.38, 8, .15);
        NuclearVisuals.label(main, "START", 'w', 1.07, 9.25, 5.4, .128);
        NuclearVisuals.label(main, "STOP", 'w', 1.06, 9.25, 10.84, .128);
        n.part("main", main);
        n.part("start", List.of(box(.7, 6.1, 4.1, 1.3, 7.9, 5.9, "led_green")));
        n.part("stop", List.of(box(.7, 6.1, 10.1, 1.3, 7.9, 11.9, "red")));
        n.part("led_link", List.of(box(.8, 10.6, 7.6, 1.3, 11.4, 8.4, "led_amber")));
        n.origin("start", 1, 7, 5).origin("stop", 1, 7, 11);
        n.hitbox(1, 0, 1, 15.5, 2, 15).hitbox(2, 2, 2, 15, 15, 14)
            .hitbox(.7, 4, 3, 2, 13, 13);
        return List.of(n);
    }
}
