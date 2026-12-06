package mods.eln.nuclear;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** Player-facing operating indication. The saved work state and public telemetry stay stable. */
enum NuclearDisplayState {
    UNFORMED, UNAVAILABLE, OFF, READY, RUNNING, STOPPING, COOLDOWN, BLOCKED, FAULT, EMERGENCY,
    WAITING_FOR_FUEL, WAITING_FOR_WATER;

    String key() { return name().toLowerCase(Locale.ROOT); }

    Component text() { return Component.translatable("eln.nuclear.display." + key()); }

    static NuclearDisplayState read(String key) {
        for (var state : values()) if (state.key().equals(key)) return state;
        return UNAVAILABLE;
    }
}
