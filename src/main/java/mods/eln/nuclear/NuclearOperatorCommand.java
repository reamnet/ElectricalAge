package mods.eln.nuclear;

/** Commands shared by the physical controls and the board menu. Parameters are integer game percentages. */
enum NuclearOperatorCommand {
    START, STOP, MANUAL, AUTOMATIC, DEMAND, LIMIT, TOGGLE_FUEL, TOGGLE_WASTE,
    BANK_A, BANK_B, BANK_C, BANK_D, MASTER, HOLD, AZ5, RESET, ACKNOWLEDGE, LAMP_TEST, AUXILIARY;

    static NuclearOperatorCommand read(int index) {
        var commands = values();
        return index >= 0 && index < commands.length ? commands[index] : null;
    }

    boolean valid(int value) {
        return switch (this) {
            case DEMAND, LIMIT, AUXILIARY, BANK_A, BANK_B, BANK_C, BANK_D, MASTER -> NuclearOperation.percent(value);
            default -> value == 0;
        };
    }

    int bank() { return ordinal() - BANK_A.ordinal(); }
}
