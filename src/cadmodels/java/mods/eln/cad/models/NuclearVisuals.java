package mods.eln.cad.models;

import java.util.List;
import static mods.eln.cad.models.Mc.box;

/** Shared front-facing, individually addressable indicator lenses. */
final class NuclearVisuals {
    private NuclearVisuals() { }
    static void indicators(NodeModel model, double x) {
        String[] names = {"led_run", "led_cool", "led_fault", "led_unavailable"};
        String[] materials = {"led_green", "led_amber", "red", "steel"};
        double[] z = {4, 6.5, 9, 11.5};
        for (int i = 0; i < names.length; i++) {
            double[] hy = {.3, .7, .65, .25};
            double[] hz = {.7, .3, .65, .85};
            model.part(names[i], List.of(box(x - .2, 10 - hy[i], z[i] - hz[i],
                x + .2, 10 + hy[i], z[i] + hz[i], materials[i])));
        }
    }
}
