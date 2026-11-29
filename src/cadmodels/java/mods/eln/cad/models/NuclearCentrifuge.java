package mods.eln.cad.models;

import java.util.ArrayList;
import java.util.List;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;
import static mods.eln.cad.models.Mc.prism;

/** A fictional processor: floor skid, chamber, motor and control/access faces. Front is XN. */
public final class NuclearCentrifuge {
    private NuclearCentrifuge() { }

    public static List<NodeModel> models() {
        List<Mesh> main = new ArrayList<>();
        main.add(box(1, 0, 1, 15, 1.5, 15, "darksteel"));
        main.add(box(2, 1.5, 2, 14, 6.5, 14, "paint"));
        main.add(box(2.3, 6.5, 2.3, 13.7, 7.2, 13.7, "darksteel"));
        main.add(prism('y', 8, 8, 4.1, 7.2, 13.4, "steel", 12));
        main.add(prism('y', 8, 8, 4.4, 13.4, 14.1, "darksteel", 12));
        // Motor and belt housing on the back of the cabinet.
        main.add(box(12.5, 2.1, 5, 15, 5.9, 11, "castiron"));
        main.add(prism('z', 14.2, 4, 1.1, 4, 12, "steel", 12));
        // Input and output access hatches and the electrical terminal on the side.
        main.add(box(1.75, 2.1, 2.6, 2.0, 4.2, 5.4, "steel"));
        main.add(box(1.75, 2.1, 10.6, 2.0, 4.2, 13.4, "steel"));
        // Both powered flanks use the standard EA floor-lug terminal.
        main.add(box(5, .2, .8, 11, 1.3, 1.2, "darksteel"));
        main.add(box(5, .2, 14.8, 11, 1.3, 15.2, "darksteel"));
        main.addAll(OilKit.turned(OilKit.terminalPlate(), 1));
        main.addAll(OilKit.turned(OilKit.terminalPlate(), 3));
        // Control plate on the front with two contrasting indicators.
        List<List<Mesh>> controls = MachineKit.controlBox(main, 2.4, 5.3, 8.0);
        List<Mesh> rotor = new ArrayList<>();
        rotor.add(prism('y', 8, 8, 3.1, 14.3, 14.9, "castiron", 12));
        rotor.add(box(7.5, 14.9, 5.8, 8.5, 15.2, 10.2, "brass"));
        NodeModel model = new NodeModel("nuclearcentrifuge", OilKit.PAINT_200V);
        model.part("main", main);
        model.part("rotor", rotor);
        model.part("ledpower", controls.get(0));
        model.part("ledrun", controls.get(1));
        model.part("toggle", controls.get(2));
        model.origin("rotor", 8, 14.3, 8).spin("rotor", 'y');
        model.hitbox(0.25, 0, 1, 15.4, 15.2, 15);
        model.hitbox(4.25, 0, 0, 11.75, 4.5, 1);
        model.hitbox(4.25, 0, 15, 11.75, 4.5, 16);
        return List.of(model);
    }
}
