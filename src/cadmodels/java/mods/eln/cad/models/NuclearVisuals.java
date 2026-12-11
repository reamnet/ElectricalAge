package mods.eln.cad.models;

import java.util.List;
import java.util.Map;
import org.erisia.cad.Mesh;
import static mods.eln.cad.models.Mc.box;

/** Shared front-facing, individually addressable indicator lenses. */
final class NuclearVisuals {
    private NuclearVisuals() { }
    private static final Map<Character, String> GLYPHS = Map.ofEntries(
        Map.entry('A', "010 101 111 101 101"),
        Map.entry('B', "110 101 110 101 110"),
        Map.entry('G', "111 100 101 101 111"),
        Map.entry('H', "101 101 111 101 101"),
        Map.entry('Q', "111 101 101 111 001"),
        Map.entry('V', "101 101 101 101 010"),
        Map.entry('X', "101 101 010 101 101"),
        Map.entry('Y', "101 101 010 010 010"),
        Map.entry('Z', "111 001 010 100 111"),
        Map.entry('5', "111 100 111 001 111"),
        Map.entry('%', "101 001 010 100 101"),
        Map.entry('.', "000 000 000 000 010"),
        Map.entry('+', "000 010 111 010 000"),
        Map.entry('-', "000 000 111 000 000"),
        Map.entry('C', "111 100 100 100 111"),
        Map.entry('D', "110 101 101 101 110"),
        Map.entry('E', "111 100 110 100 111"),
        Map.entry('F', "111 100 110 100 100"),
        Map.entry('I', "111 010 010 010 111"),
        Map.entry('K', "101 110 100 110 101"),
        Map.entry('L', "100 100 100 100 111"),
        Map.entry('M', "101 111 111 101 101"),
        Map.entry('N', "101 111 111 111 101"),
        Map.entry('O', "111 101 101 101 111"),
        Map.entry('P', "110 101 110 100 100"),
        Map.entry('R', "110 101 110 101 101"),
        Map.entry('S', "111 100 111 001 111"),
        Map.entry('T', "111 010 010 010 010"),
        Map.entry('U', "101 101 101 101 111"),
        Map.entry('W', "101 101 111 111 101"));

    /** Small recessed industrial stencils on the cabinet faces and roof. */
    static void label(List<Mesh> model, String text, char face, double plane, double top, double center, double px) {
        double left = center - (text.length() * 4 - 1) * px / 2;
        for (int i = 0; i < text.length(); i++) {
            String glyph = GLYPHS.get(text.charAt(i));
            if (glyph == null) continue;
            for (int row = 0; row < 5; row++) {
                for (int col = 0; col < 3; col++) {
                    if (glyph.charAt(4 * row + col) != '1') continue;
                    double u = left + (4 * i + col) * px;
                    double v = top - row * px;
                    Mesh pixel = switch (face) {
                        case 'w' -> box(plane, v - px, u, plane + .01, v, u + px, "white", "w");
                        case 'e' -> box(plane - .01, v - px, -u - px, plane, v, -u, "white", "e");
                        case 'n' -> box(-u - px, v - px, plane, -u, v, plane + .01, "white", "n");
                        case 'u' -> box(v - px, plane - .01, u, v, plane, u + px, "white", "u");
                        default -> throw new IllegalArgumentException("Unsupported label face " + face);
                    };
                    model.add(pixel.layer(1).free("painted instrument label"));
                }
            }
        }
    }

    static void indicators(NodeModel model, double x) {
        String[] names = {"led_run", "led_cool", "led_fault", "led_unavailable", "led_ready", "led_blocked", "led_idle", "led_stop", "led_unformed"};
        String[] materials = {"led_green", "led_amber", "red", "steel", "led_green", "led_amber", "ceramic", "led_amber", "blue"};
        double[] z = {3, 4.25, 5.5, 6.75, 8, 9.25, 10.5, 11.75, 13};
        double[] hy = {.3, .7, .52, .25, .46, .60, .27, .34, .55};
        double[] hz = {.51, .3, .45, .51, .4, .42, .52, .42, .27};
        for (int i = 0; i < names.length; i++) {
            model.part(names[i], List.of(box(x - .2, 10 - hy[i], z[i] - hz[i],
                x + .2, 10 + hy[i], z[i] + hz[i], materials[i])));
        }
    }
}
