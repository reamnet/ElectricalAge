package mods.eln.nuclear;

import net.minecraft.network.chat.Component;

import java.util.Locale;

final class NuclearReactorStatusText {
    private NuclearReactorStatusText() {}

    static Component state(NuclearReactorStatus status) {
        String state = status.available() ? status.state().name().toLowerCase(Locale.ROOT) : "unavailable";
        return Component.translatable("eln.nuclear.reactor." + state);
    }
}
