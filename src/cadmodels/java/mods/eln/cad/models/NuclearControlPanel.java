package mods.eln.cad.models;

import java.util.List;
import static mods.eln.cad.models.Mc.box;

/** Floor-standing linked console, with independently travelling push buttons. */
public final class NuclearControlPanel {
    private NuclearControlPanel() { }
    public static List<NodeModel> models() {
        NodeModel n = new NodeModel("nuclearcontrolpanel", OilKit.PAINT_200V);
        n.part("main", List.of(box(2, 1, 2, 15, 15, 14, "paint"),
            box(1, 0, 1, 15.5, 2, 15, "darksteel"),
            box(1.2, 4, 3, 2.1, 13, 13, "castiron"),
            box(1, 12, 4, 1.2, 13, 12, "steel")));
        n.part("start", List.of(box(.7, 6.1, 4.1, 1.3, 7.9, 5.9, "led_green")));
        n.part("stop", List.of(box(.7, 6.1, 10.1, 1.3, 7.9, 11.9, "red")));
        n.part("led_link", List.of(box(.8, 10.6, 7.6, 1.3, 11.4, 8.4, "led_amber")));
        n.origin("start", 1, 7, 5).origin("stop", 1, 7, 11);
        n.hitbox(1, 0, 1, 15.5, 2, 15).hitbox(2, 2, 2, 15, 15, 14)
            .hitbox(.7, 4, 3, 2, 13, 13);
        return List.of(n);
    }
}
