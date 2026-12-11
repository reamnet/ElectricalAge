package mods.eln.nuclear;

import mods.eln.nuclear.layout.BoardLayout.Control;

/** Commands shared by the physical controls and the board menu. Parameters are integer game percentages. */
enum NuclearOperatorCommand {
    START, STOP, MANUAL, AUTOMATIC, DEMAND, LIMIT, TOGGLE_FUEL, TOGGLE_WASTE,
    BANK_A, BANK_B, BANK_C, BANK_D, MASTER, HOLD, AZ5, RESET, ACKNOWLEDGE, LAMP_TEST, AUXILIARY,
    EQUIPMENT_LINK, EQUIPMENT_UNLINK, EQUIPMENT_SET, EQUIPMENT_AUTO, LOAD_ASSEMBLY, TAKE_SPENT, TOGGLE_REFUEL, SANDBOX_INTENSITY,
    FLUID_ACTION, WING_CONTROL;

    static NuclearOperatorCommand read(int index) {
        var commands = values();
        return index >= 0 && index < commands.length ? commands[index] : null;
    }

    boolean valid(int value) {
        return switch (this) {
            case SANDBOX_INTENSITY, DEMAND, LIMIT, AUXILIARY, BANK_A, BANK_B, BANK_C, BANK_D, MASTER -> NuclearOperation.percent(value);
            case EQUIPMENT_LINK, EQUIPMENT_UNLINK, EQUIPMENT_AUTO -> value >= 0 && value < NuclearEquipmentLinks.Role.values().length;
            case FLUID_ACTION -> value >= 0 && value <= NuclearFluidModule.UNLINK_MODULE;
            case EQUIPMENT_SET -> value >= 0 && value < NuclearEquipmentLinks.Role.values().length * 101;
            case WING_CONTROL -> value >= Control.WATER_OPEN.ordinal() && value < Control.values().length;
            default -> value == 0;
        };
    }

    int bank() { return ordinal() - BANK_A.ordinal(); }
}
