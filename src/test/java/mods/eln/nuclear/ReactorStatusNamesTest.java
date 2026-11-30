package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the public stable reactor state names and the exact NBT field keys
 * used by the tracking status codec. State is carried as an identity string,
 * never as an ordinal number or display text.
 */
class ReactorStatusNamesTest {
    private static final Set<String> PINNED_KEYS = Set.of(
        "formed", "available", "state", "work", "shell_k", "water", "steam_mb_s", "damage");
    private static final int PINNED_WORK = 241;
    private static final double PINNED_SHELL_K = 333.15;
    private static final double PINNED_WATER = 0.5;
    private static final double PINNED_STEAM_MB_S = 25.0;
    private static final int PINNED_DAMAGE = 7;

    /** A formed and available snapshot whose numeric readings are all nonzero. */
    private static NuclearReactorStatus available(NuclearReactorState state) {
        return new NuclearReactorStatus(true, true, state, PINNED_WORK, PINNED_SHELL_K,
            PINNED_WATER, PINNED_STEAM_MB_S, PINNED_DAMAGE);
    }

    private static CompoundTag encode(NuclearReactorStatus status) {
        return (CompoundTag) NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, status).getOrThrow();
    }

    @Test
    void pinsTheFiveExactPublicStateNames() {
        assertArrayEquals(new String[]{"OFF", "RUNNING", "COOLDOWN", "DAMAGED", "FAILED"},
            Arrays.stream(NuclearReactorState.values()).map(Enum::name).toArray(String[]::new));
    }

    @Test
    void roundTripsEveryAvailableStateWithNonzeroTelemetryAndExactFieldKeys() {
        for (NuclearReactorState state : NuclearReactorState.values()) {
            var status = available(state);
            var encoded = encode(status);
            assertEquals(state.name(), encoded.getString("state").orElseThrow(),
                state + " must be stored as its exact stable name string");
            assertEquals(PINNED_KEYS, encoded.keySet(),
                state + " must use exactly the pinned public field keys");
            assertEquals(true, encoded.getBoolean("formed").orElseThrow(), state + " formed flag");
            assertEquals(true, encoded.getBoolean("available").orElseThrow(), state + " available flag");
            assertEquals(PINNED_WORK, encoded.getInt("work").orElseThrow(), state + " work");
            assertEquals(PINNED_SHELL_K, encoded.getDouble("shell_k").orElseThrow(), 0.0, state + " shell_k");
            assertEquals(PINNED_WATER, encoded.getDouble("water").orElseThrow(), 0.0, state + " water");
            assertEquals(PINNED_STEAM_MB_S, encoded.getDouble("steam_mb_s").orElseThrow(), 0.0, state + " steam_mb_s");
            assertEquals(PINNED_DAMAGE, encoded.getInt("damage").orElseThrow(), state + " damage");
            assertEquals(status, NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow(),
                state + " must round-trip exactly");
        }
    }

    @Test
    void rejectsOrdinalNbtNumbersInPlaceOfTheStateString() {
        for (NuclearReactorState state : NuclearReactorState.values()) {
            var asOrdinalInt = encode(available(state));
            asOrdinalInt.remove("state");
            asOrdinalInt.putInt("state", state.ordinal());
            assertTrue(NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, asOrdinalInt).result().isEmpty(),
                state + " must reject an ordinal int NBT number");

            var asOrdinalDouble = encode(available(state));
            asOrdinalDouble.remove("state");
            asOrdinalDouble.putDouble("state", state.ordinal());
            assertTrue(NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, asOrdinalDouble).result().isEmpty(),
                state + " must reject an ordinal double NBT number");
        }
    }

    @Test
    void rejectsUnknownOrMangledStateText() {
        for (String invalid : new String[]{"", "off", "Off", "Running", "run", "COOL-DOWN",
            "OFF ", " FAILED", "MELTDOWN", "IDLE", "1"}) {
            var tag = encode(available(NuclearReactorState.RUNNING));
            tag.putString("state", invalid);
            assertTrue(NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, tag).result().isEmpty(),
                "state text must be rejected: " + invalid);
        }
    }
}
