package mods.eln.nuclear;

import net.minecraft.network.chat.Component;

import java.util.Locale;

enum NuclearCommandFeedback {
    ACCEPTED, INVALID, UNAVAILABLE, UNAUTHORIZED, RATE_LIMIT, RESET, EMERGENCY,
    FAILED, RUNNING, COOLDOWN, WATER, SPENT, FUEL, MANUAL, UNSUPPORTED, DISCONNECTED, EXTERNAL, INVENTORY, NO_SPENT,
    MANUAL_SANDBOX, SANDBOX_LOCKED, FLUID_LOCAL, FLUID_REMOTE, EVENT_NOT_ARMED, FIELD_UNAVAILABLE;

    Component text() {
        return Component.translatable(this == ACCEPTED ? "eln.nuclear.board.accepted"
            : "eln.nuclear.board.reject." + name().toLowerCase(Locale.ROOT));
    }
}
