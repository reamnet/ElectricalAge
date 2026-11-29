package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;
import static mods.eln.cad.models.Mc.prism;

/** One-cell fictional rod former, front at XN; the tooling travels vertically. */
public final class NuclearRodFormer {
    private NuclearRodFormer() { }

    public static List<NodeModel> models() {
        List<Mesh> main = new ArrayList<>();
        main.add(box(1, 0, 1, 15, 2, 15, "darksteel"));
        main.add(box(2, 2, 2, 14, 4, 14, "paint"));
        // The open tooling bay shows a capped blank held in the forming die.
        main.add(box(3, 4, 3, 13, 4.6, 13, "steel"));
        main.add(box(10.5, 4.6, 3, 13, 12.5, 13, "paint"));
        main.add(box(3, 4.6, 3, 10.5, 12.5, 4.3, "castiron"));
        main.add(box(3, 4.6, 11.7, 10.5, 12.5, 13, "castiron"));
        main.add(box(2.5, 12.5, 2.5, 13.5, 14.5, 13.5, "darksteel"));
        main.add(box(4, 14.5, 4, 12, 15, 12, "paint"));
        main.add(prism('y', 8, 8, 1.1, 4.6, 7.5, "brass", 8));
        main.add(prism('y', 8, 8, 0.6, 7.5, 8.4, "steel", 8));
        main.add(box(5, 0.2, .8, 11, 1.8, 1.2, "darksteel"));
        main.add(box(5, 0.2, 14.8, 11, 1.8, 15.2, "darksteel"));
        main.addAll(OilKit.turned(OilKit.terminalPlate(), 1));
        main.addAll(OilKit.turned(OilKit.terminalPlate(), 3));
        // Front-mounted switch, three separately addressable lenses.
        main.add(box(2.5, 3.8, 6.5, 3.5, 9, 9.5, "darksteel"));
        main.add(box(1.5, 6, 6.5, 3.05, 9, 9.5, "darksteel"));
        main.add(box(1.3, 6.8, 7.7, 1.5, 7.2, 8.3, "steel"));
        List<Mesh> power = List.of(prism('x', 8.5, 7, .25, 1.3, 1.5, "led_green", 8));
        List<Mesh> run = List.of(prism('x', 8.5, 8, .25, 1.3, 1.5, "led_amber", 8));
        List<Mesh> fault = List.of(prism('x', 8.5, 9, .25, 1.3, 1.5, "red", 8));
        List<Mesh> toggle = List.of(box(.7, 6.93, 7.93, 1.5, 7.07, 8.07, "steel"),
            box(.5, 6.8, 7.8, .75, 7.2, 8.2, "red"));
        List<Mesh> press = List.of(prism('y', 8, 8, 1.3, 10, 12.5, "steel", 8),
            prism('y', 8, 8, 2, 9.5, 10, "castiron", 8));
        NodeModel model = new NodeModel("nuclearrodformer", OilKit.PAINT_200V);
        model.part("main", main);
        model.part("press", press);
        model.part("toggle", toggle);
        model.part("ledpower", power);
        model.part("ledrun", run);
        model.part("ledfault", fault);
        model.origin("press", 8, 10.5, 8);
        model.origin("toggle", 1.5, 7, 8);
        model.hitbox(1, 0, 1, 15, 2, 15);
        model.hitbox(2, 2, 2, 14, 15, 14);
        model.hitbox(1.3, 6, 6.5, 2, 9, 9.5);
        model.hitbox(4.25, 0, 0, 11.75, 4.5, 1);
        model.hitbox(4.25, 0, 15, 11.75, 4.5, 16);
        return List.of(model);
    }
}
