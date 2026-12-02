package mods.eln.nuclear.hazard;

import net.minecraft.network.chat.Component;

/**
 * Presentation-only dosimeter text for the native action bar.
 * An available sample formats its bounded points value as the sole
 * localization argument; an unavailable sample uses the dedicated
 * argument-free key. The sampled tick and the availability flag are never
 * passed as raw localization arguments. Translation strings are supplied by
 * a later data task.
 */
public final class NuclearDosimeterText {
    public static final String AVAILABLE_KEY = "message.eln.nuclear_dosimeter.points";
    public static final String UNAVAILABLE_KEY = "message.eln.nuclear_dosimeter.unavailable";

    private NuclearDosimeterText() {
    }

    public static Component reading(NuclearDetectorReading value) {
        if (value.available()) {
            return Component.translatable(AVAILABLE_KEY, value.points());
        }
        return Component.translatable(UNAVAILABLE_KEY);
    }
}
