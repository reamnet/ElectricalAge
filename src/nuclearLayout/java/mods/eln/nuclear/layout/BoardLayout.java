package mods.eln.nuclear.layout;

import java.util.List;

/** Front-XN CAD coordinates in pixels relative to the center foundation cell. */
public final class BoardLayout {
    public enum Control {
        START(8, -13, "START", "led_green"), STOP(8, -9, "STOP", "red"),
        MANUAL(8, -5, "MAN", "blue"), AUTOMATIC(8, -1, "AUTO", "blue"),
        DEMAND_DOWN(12, -13, "REQ-", "steel"), DEMAND_UP(12, -9, "REQ+", "steel"),
        LIMIT_DOWN(12, -5, "LIM-", "steel"), LIMIT_UP(12, -1, "LIM+", "steel"),
        FUEL(16, -12, "FUEL", "led_green"), WASTE(16, -7, "WASTE", "led_amber"),
        MENU(16, -2, "VIEW", "blue"),
        A_UP(16, 1.4, "A+", "steel"), B_UP(16, 5.8, "B+", "steel"),
        C_UP(16, 10.2, "C+", "steel"), D_UP(16, 14.6, "D+", "steel"),
        A_DOWN(12, 1.4, "A-", "darksteel"), B_DOWN(12, 5.8, "B-", "darksteel"),
        C_DOWN(12, 10.2, "C-", "darksteel"), D_DOWN(12, 14.6, "D-", "darksteel"),
        MASTER_UP(8, 3, "ALL+", "steel"), MASTER_DOWN(8, 8, "ALL-", "darksteel"),
        HOLD(8, 13, "HOLD", "led_amber"),
        AZ5(13, 25, "AZ-5", "red"), RESET(8, 19, "RESET", "steel"),
        ACK(8, 24, "ACK", "led_amber"), LAMP_TEST(8, 29, "TEST", "blue");

        public final double y, z;
        public final String stencil, finish;

        Control(double y, double z, String stencil, String finish) {
            this.y = y;
            this.z = z;
            this.stencil = stencil;
            this.finish = finish;
        }

        public double halfHeight() { return this == AZ5 ? 1.55 : .70; }
        public double halfWidth() { return this == AZ5 ? 2.65 : 1.00; }
        public double front() { return this == AZ5 ? .8 : 1.55; }
        public boolean toggle() { return this == FUEL || this == WASTE; }
        public String part() { return "control_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    /** Top half instruments. Each has its own CAD needle, scale and label. */
    public enum Gauge {
        OUTPUT(25.5, -12, "POWER"), DEMAND(25.5, -4, "REQUEST"),
        WATER(19.8, -12, "WATER"), TEMPERATURE(19.8, -4, "TEMP"),
        PRESSURE(25.5, 20, "PRESS"), STEAM(25.5, 28, "STEAM"),
        FUEL(19.8, 20, "FUEL"), STABILITY(19.8, 28, "STABLE");

        public final double y, z;
        public final String stencil;

        Gauge(double y, double z, String stencil) {
            this.y = y;
            this.z = z;
            this.stencil = stencil;
        }

        public String part() { return "gauge_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Lamp {
        AUTO(5, -13, "AUTO", "blue"), STATE(5, -8, "RUN", "led_green"),
        LINK(5, -3, "LINK", "led_green"), MOVING(5, 2, "MOVE", "led_amber"),
        STATIONARY(5, 7.5, "HOLD", "led_green"), COOLDOWN(5, 13, "COOL", "blue"),
        WATER(5, 18.5, "WATER", "blue"), STEAM(5, 22.5, "STEAM", "led_green"),
        FUEL(5, 26.5, "FUEL", "led_green"), WASTE(5, 30, "WASTE", "led_amber"),
        EMERGENCY(16, 18.5, "TRIP", "red"), CRITICAL(16, 24, "CRIT", "led_amber"),
        FAULT(16, 29.5, "FAULT", "red");

        public final double y, z;
        public final String stencil, finish;

        Lamp(double y, double z, String stencil, String finish) {
            this.y = y;
            this.z = z;
            this.stencil = stencil;
            this.finish = finish;
        }

        public String part() { return "lamp_" + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final List<String> HEADINGS = List.of("REACTOR CONTROL", "CONTROL RODS", "PROTECTION");
    public static final int MASTER = 4;
    public static final double ROD_TRAVEL = 7;
    public static final double ROD_MIDPOINT = 23.6;

    public static double rodCenter(int bank) { return 1.6 + bank * 3.2; }

    private BoardLayout() { }
}
