package mods.eln.cad.models;

import mods.eln.nuclear.layout.BoardLayout;
import mods.eln.nuclear.layout.BoardLayout.Control;
import mods.eln.nuclear.layout.BoardLayout.Gauge;
import mods.eln.nuclear.layout.BoardLayout.Lamp;
import org.erisia.cad.Mesh;

import java.util.ArrayList;
import java.util.List;

import static mods.eln.cad.models.Mc.box;
import static mods.eln.cad.models.Mc.prism;

/** Steel desk with independently modeled controls, gauge needles and annunciator lenses. */
public final class NuclearOperatorBoard {
    private NuclearOperatorBoard() { }

    public static List<NodeModel> models() {
        var out = new ArrayList<NodeModel>();
        out.add(board("nuclear_advanced_board", false));
        out.add(board("nuclear_main_console", true));
        for (String device : List.of("nuclear_rod_panel", "nuclear_alarm_panel", "nuclear_power_meter",
            "nuclear_emergency_station", "nuclear_monitor")) out.add(remote(device));
        return List.copyOf(out);
    }

    private static NodeModel board(String id, boolean wide) {
        var model = new NodeModel(id, "paint_heater");
        List<Mesh> main = new ArrayList<>(List.of(
            box(1.4, 0, -16, 15, 2.7, 32, "darksteel"),
            box(2.5, 2.7, -16, 14, 17.7, 32, "paint"),
            box(4, 17.7, -15.90, 13, 29.6, 31.90, "darksteel"),
            OilKit.obox(Mc.v(4.2, 17.9, 8), Mc.v(.77, .64, 0), Mc.v(-.64, .77, 0), Mc.v(0, 0, 1),
                2.2, .56, 23.82, "steel"),
            box(3.7, 29.35, -16, 13.6, 30.65, 32, "darksteel"),
            box(2.2, 2.86, -15.6, 2.55, 6.8, 31.6, "castiron")));
        for (int section = 0; section < 3; section++) {
            int z = -16 + section * 16;
            String trim = switch (section) {
                case 0 -> "paint_green";
                case 1 -> "paint_lp";
                default -> "brass";
            };
            main.add(box(2.28, 6.95, z + .10, 2.53, 17.1, z + 15.90, "steel"));
            main.add(box(3.74, 18.06, z + .25, 4.05, 29.15, z + 15.75, "darksteel"));
            main.add(box(3.58, 29.40, z + .19, 3.70, 29.58, z + 15.81, trim, "w")
                .layer(1).free("painted console section stripe"));
            NuclearVisuals.label(main, BoardLayout.HEADINGS.get(section), 'w', 3.48, 30.40, z + 8, .166);
            for (double s : new double[]{z + .65, z + 15.35}) {
                main.add(prism('x', 7.54, s, .21, 2.02, 2.38, "darksteel", 6));
                main.add(prism('x', 28.67, s, .23, 3.50, 3.86, "steel", 6));
            }
            main.add(box(13.92, 4.2, z + 2.8, 14.38, 12.6, z + 13.2, "steel"));
            for (int grille = 0; grille < 6; grille++) {
                double y = 4.7 + grille * 1.2;
                main.add(box(14.31, y, z + 3.3, 14.63, y + .37, z + 12.7, "louvre"));
            }
            main.add(prism('x', 3.8, z + 8, .7, 13.85, 14.96, section == 1 ? "brass" : "rubber"));
        }
        display(main, BoardLayout.OPERATIONS_DISPLAY, "paint_green");
        display(main, BoardLayout.SUPPLIES_DISPLAY, "brass");
        NuclearVisuals.label(main, "AUX", 'e', 14.43, 13.25, -8, .16);
        for (Control control : Control.values()) {
            if (control.wing()) {
                if (wide) wingControl(model, main, control);
            } else control(model, main, control);
        }
        for (Gauge gauge : Gauge.values()) gauge(model, main, gauge.part(), gauge.y, gauge.z, gauge.stencil);
        for (Lamp lamp : Lamp.values()) lamp(model, main, lamp.part(), lamp.y, lamp.z, lamp.stencil, lamp.finish, 2.15);
        for (int bank = 0; bank <= BoardLayout.MASTER; bank++) {
            double z = BoardLayout.rodCenter(bank);
            main.add(box(3.12, 19.35, z - .73, 3.83, 27.8, z + .73, "rubber"));
            for (int i = 0; i < 6; i++) {
                double y = 20.1 + i * 1.4;
                main.add(box(3.40, y - .07, z + .82, 3.79, y + .07, z + 1.10, "white")
                    .free("painted rod scale"));
            }
            NuclearVisuals.label(main, bank == BoardLayout.MASTER ? "M" : "ABCD".substring(bank, bank + 1),
                'w', 3.52, 28.96, z, .205);
            model.part("rod_" + bank, List.of(box(2.90, BoardLayout.ROD_MIDPOINT - .26, z - .62,
                3.24, BoardLayout.ROD_MIDPOINT + .26, z + .62, bank == BoardLayout.MASTER ? "led_amber" : "led_green")));
        }
        if (wide) {
            wing(main, BoardLayout.POWER_WING, "POWER", "FUEL AND FLUIDS", "paint_green");
            wing(main, BoardLayout.SERVICES_WING, "SERVICES", "AUXILIARY AND EVENT", "brass");
        }
        model.part("main", main);
        checkEnvelope(model, box(0, 0, wide ? -32 : -16, 16, 32, wide ? 48 : 32, "steel"));
        return model;
    }

    private static void wing(List<Mesh> main, double z, String heading, String controls, String trim) {
        main.add(box(1.4, 0, z - 7.96, 15, 2.7, z + 7.96, "darksteel"));
        main.add(box(2.5, 2.7, z - 7.96, 14, 17.7, z + 7.96, "paint"));
        main.add(box(4, 17.7, z - 7.85, 13, 29.6, z + 7.85, "darksteel"));
        main.add(box(3.19, 18.22, z - 7.35, 4.14, 29.09, z + 7.35, "steel"));
        main.add(box(BoardLayout.DISPLAY_FRONT, 18.59, z - 6.95, 3.28, 28.75, z + 6.95, "rubber"));
        main.add(box(3.7, 29.35, z - 7.94, 13.6, 30.65, z + 7.94, "darksteel"));
        main.add(box(3.58, 29.43, z - 7.62, 3.70, 29.64, z + 7.62, trim, "w")
            .layer(1).free("painted console wing stripe"));
        NuclearVisuals.label(main, heading, 'w', 3.48, 30.40, z, .185);
        main.add(box(2.14, 2.78, z - 7.62, 2.58, 16.66, z + 7.62, "castiron"));
        main.add(box(2.06, 15.58, z - 7.38, 2.23, 16.50, z + 7.38, "darksteel"));
        NuclearVisuals.label(main, controls, 'w', 2.02, 16.37, z, .13);
        main.add(box(1.98, 2.88, z - 7.38, 2.23, 3.62, z + 7.38, "rubber"));
    }

    private static void wingControl(NodeModel model, List<Mesh> main, Control control) {
        double y = control.y, z = control.z, h = control.halfHeight(), w = control.halfWidth();
        double face = control.front();
        main.add(box(1.87, y - h - .10, z - w - .18, 2.21, y + h + .10, z + w + .18, "darksteel"));
        var cap = new ArrayList<>(List.of(box(face, y - h, z - w, 1.93, y + h, z + w, control.finish)));
        double glyph = Math.min(.184, (2 * w - .38) / (4 * control.stencil.length() - 1));
        NuclearVisuals.label(cap, control.stencil, 'w', face - .016, y + 2.5 * glyph, z, glyph);
        model.part(control.part(), cap);
        model.origin(control.part(), 2, y, z);
        model.part(control.lamp(), List.of(box(1.84, y + .89, z - .53, 2.17, y + 1.04, z + .53,
            control.wingRow >= 10 ? "led_amber" : "led_green")));
    }

    private static void checkEnvelope(NodeModel model, Mesh envelope) {
        for (var part : model.parts.values()) {
            for (var solid : part.solids) part.within(solid, envelope);
        }
    }

    private static void display(List<Mesh> main, double z, String trim) {
        main.add(box(3.19, 18.27, z - 6.95, 3.77, 23.19, z + 6.95, "steel"));
        main.add(box(BoardLayout.DISPLAY_FRONT, 18.58, z - 6.62, 3.24, 22.89, z + 6.62, "rubber"));
        main.add(box(3.13, 18.34, z - 6.62, 3.23, 18.53, z + 6.62, trim));
    }

    private static void control(NodeModel model, List<Mesh> main, Control c) {
        double y = c.y;
        double z = c.z;
        double h = c.halfHeight();
        double w = c.halfWidth();
        main.add(box(1.88, y - h - .13, z - w - .18, 2.57, y + h + .13, z + w + .18,
            c == Control.AZ5 ? "red" : "darksteel"));
        if (c.toggle()) {
            model.part(c.part(), List.of(box(c.front(), y - .11, z - .23, 2.22, y + .11, z + .23, "steel"),
                box(c.front() - .12, y - .17, z - .32, c.front() + .23, y + .17, z + .32, c.finish)));
        } else {
            var cap = new ArrayList<>(List.of(box(c.front(), y - h, z - w, 1.96, y + h, z + w, c.finish)));
            if (c == Control.AZ5) NuclearVisuals.label(cap, c.stencil, 'w', c.front() - .03, y + .63, z, .23);
            model.part(c.part(), cap);
        }
        model.origin(c.part(), 2, y, z);
        if (c == Control.AZ5) {
            for (double end : new double[]{z - w - .52, z + w + .24})
                main.add(box(.88, y - h - .13, end, 2.36, y + h + .18, end + .28, "brass"));
        } else NuclearVisuals.label(main, c.stencil, 'w', 2.09, y + 1.62, z, .148);
    }

    private static void gauge(NodeModel model, List<Mesh> main, String part, double y, double z, String label) {
        main.add(prism('x', y, z, 1.85, 3.03, 3.86, "steel", 16));
        main.add(prism('x', y, z, 1.57, 2.94, 3.09, "ceramic", 16));
        for (int i = -2; i <= 2; i++) {
            double theta = Math.toRadians(i * 48);
            double tickY = y + 1.33 * Math.cos(theta);
            double tickZ = z + 1.33 * Math.sin(theta);
            main.add(box(2.83, tickY - .09, tickZ - .09, 2.96, tickY + .09, tickZ + .09, "darksteel"));
        }
        model.part(part, List.of(box(2.71, y - .14, z - .075, 2.83, y + 1.17, z + .075, "red")));
        model.origin(part, 2.77, y, z);
        NuclearVisuals.label(main, label, 'w', 3.53, y + 2.56, z, .125);
    }

    private static void lamp(NodeModel model, List<Mesh> main, String part, double y, double z, String label,
                             String finish, double front) {
        main.add(box(front - .10, y - .48, z - .83, front + .52, y + .48, z + .83, "darksteel"));
        model.part(part, List.of(box(front - .18, y - .29, z - .59, front + .01, y + .29, z + .59, finish)));
        NuclearVisuals.label(main, label, 'w', front - .15, y - .61, z, .124);
    }

    private static NodeModel remote(String device) {
        var model = new NodeModel(device, OilKit.PAINT_200V);
        List<Mesh> main = new ArrayList<>(List.of(box(2.8, 0, 1, 13, 2.4, 15, "darksteel"),
            box(3.7, 2.4, 1.65, 12, 14.7, 14.35, "paint"),
            box(3.31, 3.05, 2.25, 3.85, 14.1, 13.75, "castiron"),
            box(3.15, 13.2, 1.9, 12.6, 15, 14.1, "steel")));
        String title = switch (device) {
            case "nuclear_rod_panel" -> "ROD POSITION";
            case "nuclear_alarm_panel" -> "ALARMS";
            case "nuclear_power_meter" -> "REACTOR POWER";
            case "nuclear_emergency_station" -> "EMERGENCY";
            default -> "REACTOR MONITOR";
        };
        NuclearVisuals.label(main, title, 'w', 2.90, 14.6, 8, .165);
        switch (device) {
            case "nuclear_emergency_station" -> {
                main.add(box(2.20, 7.45, 3.85, 3.51, 12.5, 12.15, "darksteel"));
                model.part(Control.AZ5.part(), List.of(box(1.8, 7.68, 4.25, 2.46, 12.40, 11.75, "red")));
                NuclearVisuals.label(main, "AZ-5", 'w', 2.92, 6.95, 8, .24);
                lamp(model, main, Lamp.EMERGENCY.part(), 4.6, 8, "TRIP", "red", 3.25);
            }
            case "nuclear_alarm_panel" -> {
                lamp(model, main, Lamp.EMERGENCY.part(), 10.8, 4.5, "TRIP", "red", 3.25);
                lamp(model, main, Lamp.CRITICAL.part(), 10.8, 8, "CRIT", "led_amber", 3.25);
                lamp(model, main, Lamp.FAULT.part(), 10.8, 11.5, "FAULT", "red", 3.25);
                lamp(model, main, Lamp.WATER.part(), 6.7, 4.5, "WATER", "blue", 3.25);
                lamp(model, main, Lamp.WASTE.part(), 6.7, 8, "WASTE", "led_amber", 3.25);
                lamp(model, main, Lamp.LINK.part(), 6.7, 11.5, "LINK", "led_green", 3.25);
            }
            case "nuclear_rod_panel" -> {
                for (int bank = 0; bank < BoardLayout.MASTER; bank++) {
                    double z = 3.65 + 2.9 * bank;
                    main.add(box(3.04, 4.5, z - .65, 3.44, 12, z + .65, "rubber"));
                    model.part("rod_" + bank, List.of(box(2.84, 8.05, z - .55, 3.13, 8.55, z + .55, "led_green")));
                    NuclearVisuals.label(main, "ABCD".substring(bank, bank + 1), 'w', 2.97, 12.88, z, .13);
                }
            }
            case "nuclear_power_meter" -> {
                gauge(model, main, Gauge.OUTPUT.part(), 9.36, 5.3, "POWER");
                gauge(model, main, Gauge.DEMAND.part(), 9.36, 10.7, "REQ");
                lamp(model, main, Lamp.LINK.part(), 4.72, 8, "LINK", "led_green", 3.25);
            }
            default -> {
                main.add(box(2.84, 5.9, 3.2, 3.44, 12.7, 12.8, "darksteel"));
                lamp(model, main, Lamp.LINK.part(), 4.5, 4.5, "LINK", "led_green", 3.25);
                lamp(model, main, Lamp.STATE.part(), 4.5, 8, "RUN", "led_green", 3.25);
                lamp(model, main, Lamp.FAULT.part(), 4.5, 11.5, "FAULT", "red", 3.25);
            }
        }
        model.part("main", main);
        checkEnvelope(model, box(0, 0, 0, 16, 16, 16, "steel"));
        return model;
    }
}
