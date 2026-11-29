package mods.eln.nuclear;

import java.util.Optional;

/**
 * The five exact stable reactor state strings saved by the later reactor
 * controller. Names are identity strings, never ordinals or display text.
 */
public enum NuclearReactorState {
    OFF,
    RUNNING,
    COOLDOWN,
    DAMAGED,
    FAILED;

    /**
     * Parses one of the five exact stable saved names.
     *
     * <p>Matching is exact and case-sensitive. A null, empty, lowercase,
     * mixed-case or otherwise unknown name returns an empty {@link Optional}.
     */
    public static Optional<NuclearReactorState> parseSavedName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        for (NuclearReactorState state : values()) {
            if (state.name().equals(name)) {
                return Optional.of(state);
            }
        }
        return Optional.empty();
    }
}
