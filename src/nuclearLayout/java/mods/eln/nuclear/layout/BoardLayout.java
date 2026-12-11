package mods.eln.nuclear.layout;

import java.util.List;

/** Front-XN CAD coordinates in pixels relative to the center foundation cell. */
public final class BoardLayout {
    public enum Control {
        START(8, -13, "START", "led_green"), STOP(8, -9, "STOP", "red"),
        MANUAL(8, -5, "MAN", "blue"), AUTOMATIC(8, -1, "AUTO", "blue"),
        DEMAND_DOWN(12, -13, "REQ-", "steel"), DEMAND_UP(12, -9, "REQ+", "steel"),
        LIMIT_DOWN(12, -5, "LIM-", "steel"), LIMIT_UP(12, -1, "LIM+", "steel"),
        FUEL(16, -12, "LOAD", "led_green"), WASTE(16, -7, "EXTRACT", "led_amber"),
        MENU(16, -2, "SCREEN", "blue"),
        A_UP(16, 1.4, "A+", "steel"), B_UP(16, 5.8, "B+", "steel"),
        C_UP(16, 10.2, "C+", "steel"), D_UP(16, 14.6, "D+", "steel"),
        A_DOWN(12, 1.4, "A-", "darksteel"), B_DOWN(12, 5.8, "B-", "darksteel"),
        C_DOWN(12, 10.2, "C-", "darksteel"), D_DOWN(12, 14.6, "D-", "darksteel"),
        MASTER_UP(8, 3, "ALL+", "steel"), MASTER_DOWN(8, 8, "ALL-", "darksteel"),
        HOLD(8, 13, "HOLD", "led_amber"),
        AZ5(13, 25, "AZ-5", "red"), RESET(8, 19, "RESET", "steel"),
        ACK(8, 24, "ACK", "led_amber"), LAMP_TEST(8, 29, "TEST", "blue"),
        WATER_OPEN(0, false, "WATER OPEN", "paint_blue"), WATER_CLOSE(0, true, "WATER CLOSE", "paint_blue"),
        WATER_DOWN(1, false, "WATER -5%", "paint_blue"), WATER_UP(1, true, "WATER +5%", "paint_blue"),
        STEAM_OPEN(2, false, "STEAM OPEN", "copper"), STEAM_CLOSE(2, true, "STEAM CLOSE", "copper"),
        STEAM_DOWN(3, false, "STEAM -5%", "copper"), STEAM_UP(3, true, "STEAM +5%", "copper"),
        LOAD_FUEL(4, false, "LOAD FUEL", "paint_green"), TAKE_SPENT(4, true, "TAKE SPENT", "paint_green"),
        AUTO_REFUEL(5, false, "AUTO REFUEL", "paint_green"), SPENT_EXTRACT(5, true, "SPENT EXTRACT", "paint_green"),
        PUMP_DOWN(6, false, "PUMP -5%", "steel"), PUMP_UP(6, true, "PUMP +5%", "steel"),
        TURBINE_DOWN(7, false, "TURBINE -5%", "steel"), TURBINE_UP(7, true, "TURBINE +5%", "steel"),
        LOAD_DOWN(8, false, "LOAD -5%", "steel"), LOAD_UP(8, true, "LOAD +5%", "steel"),
        EQUIPMENT_AUTO(9, false, "EQUIP. AUTO", "steel"), EQUIPMENT_MANUAL(9, true, "EQUIP. MANUAL", "steel"),
        EVENT_ARM(10, false, "ARM EVENT", "brass"), EVENT_PAUSE(10, true, "PAUSE EVENT", "brass"),
        EVENT_DOWN(11, false, "EVENT -5%", "brass"), EVENT_UP(11, true, "EVENT +5%", "brass");

        public final double y, z;
        public final String stencil, finish;
        public final int wingRow;

        Control(double y, double z, String stencil, String finish) {
            this(y, z, stencil, finish, -1);
        }

        Control(int row, boolean right, String stencil, String finish) {
            this(14.35 - (row % 6) * 1.98, (row < 6 ? POWER_WING : SERVICES_WING) + (right ? 3.79 : -3.79),
                stencil, finish, row);
        }

        Control(double y, double z, String stencil, String finish, int wingRow) {
            this.y = y;
            this.z = z;
            this.stencil = stencil;
            this.finish = finish;
            this.wingRow = wingRow;
        }

        public boolean wing() { return wingRow >= 0; }
        public boolean right() { return z > (wingRow < 6 ? POWER_WING : SERVICES_WING); }
        public double halfHeight() { return this == AZ5 ? 1.55 : wing() ? .75 : .70; }
        public double halfWidth() { return this == AZ5 ? 2.65 : wing() ? 3.30 : 1.00; }
        public double front() { return this == AZ5 ? .8 : wing() ? 1.49 : 1.55; }
        public boolean toggle() { return this == FUEL || this == WASTE; }
        public String part() { return "control_" + name().toLowerCase(java.util.Locale.ROOT); }
        public String lamp() { return "lamp_" + part(); }
    }

    /** Top half instruments. Each has its own CAD needle, scale and label. */
    public enum Gauge {
        OUTPUT(25.5, -12, "HEAT"), DEMAND(25.5, -4, "REQ"),
        PRESSURE(25.5, 20, "PRESS"), STEAM(25.5, 28, "STEAM");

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
        FUEL(5, 26.5, "FUEL", "led_green"), WASTE(5, 30, "SPACE", "led_green"),
        EMERGENCY(16, 18.5, "TRIP", "red"), CRITICAL(16, 24, "CRIT", "led_amber"),
        FAULT(16, 29.5, "FAULT", "red"), SANDBOX(13, 18.5, "EVENT", "led_amber"),
        RESET_READY(13, 30, "RST OK", "led_green");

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

    public static final List<String> HEADINGS = List.of("OPERATIONS", "ROD INSERTION", "PROTECTION");
    public static final double OPERATIONS_DISPLAY = -8;
    public static final double SUPPLIES_DISPLAY = 24;
    public static final double DISPLAY_FRONT = 3.06;
    public static final double POWER_WING = -24;
    public static final double SERVICES_WING = 40;
    public static final int MASTER = 4;
    public static final double ROD_TRAVEL = 7;
    public static final double ROD_MIDPOINT = 23.6;

    public static double rodCenter(int bank) { return 1.6 + bank * 3.2; }

    private BoardLayout() { }
}
