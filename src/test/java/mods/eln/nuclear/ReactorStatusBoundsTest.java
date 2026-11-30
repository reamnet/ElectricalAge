package mods.eln.nuclear;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Wire-boundary checks for {@link NuclearReactorStatus#CODEC}. Every telemetry field
 * (work, shell kelvin, water fraction, steam mB/s, damage) must independently reject
 * its documented out-of-range values when decoding, while a control validates that
 * both inclusive endpoints of every bound decode successfully.
 */
class ReactorStatusBoundsTest {
    // Documented codec bounds (see NuclearReactorStatus.CODEC).
    private static final int MIN_WORK = 0;
    private static final int MAX_WORK = NuclearGrade.MAX * NuclearReactorWork.WORK_PER_GRADE;
    private static final double MIN_SHELL_K = 0.0;
    private static final double MAX_SHELL_K = NuclearReactorStatus.MAX_SHELL_K;
    private static final double MIN_WATER = 0.0;
    private static final double MAX_WATER = 1.0;
    private static final double MIN_STEAM = 0.0;
    private static final double MAX_STEAM = Double.MAX_VALUE;
    private static final int MIN_DAMAGE = 0;
    private static final int MAX_DAMAGE = NuclearReactorWork.MAX_DAMAGE;

    // One in-range sample per field, inside the documented bounds.
    private static final int BASE_WORK = 4800;
    private static final double BASE_SHELL_K = 400.0;
    private static final double BASE_WATER = 0.5;
    private static final double BASE_STEAM = 42.0;
    private static final int BASE_DAMAGE = 7;

    /** Baseline wire payload with each telemetry field replaced independently. */
    private static JsonObject wire(int work, double shellK, double water, double steam, int damage) {
        JsonObject json = new JsonObject();
        json.addProperty("formed", true);
        json.addProperty("available", true);
        json.addProperty("state", NuclearReactorState.RUNNING.name());
        json.addProperty("work", work);
        json.addProperty("shell_k", shellK);
        json.addProperty("water", water);
        json.addProperty("steam_mb_s", steam);
        json.addProperty("damage", damage);
        return json;
    }

    private static DataResult<NuclearReactorStatus> decode(JsonObject json) {
        return NuclearReactorStatus.CODEC.parse(JsonOps.INSTANCE, json);
    }

    private static JsonObject baseline() {
        return wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE);
    }

    @Test
    void inRangeBaselineDecodes() {
        NuclearReactorStatus decoded = decode(baseline()).getOrThrow();
        assertTrue(decoded.formed() && decoded.available());
        assertEquals(NuclearReactorState.RUNNING, decoded.state());
        assertEquals(BASE_WORK, decoded.remainingWork());
        assertEquals(BASE_SHELL_K, decoded.shellKelvin());
        assertEquals(BASE_WATER, decoded.water());
        assertEquals(BASE_STEAM, decoded.steamMbPerSecond());
        assertEquals(BASE_DAMAGE, decoded.damage());
    }

    @Test
    void workRejectsDocumentedOutOfRangeValuesIndependently() {
        assertTrue(decode(wire(MIN_WORK - 1, BASE_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).isError(),
            "work below " + MIN_WORK + " must fail to decode");
        assertTrue(decode(wire(MAX_WORK + 1, BASE_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).isError(),
            "work above " + MAX_WORK + " must fail to decode");
    }

    @Test
    void shellKelvinRejectsDocumentedOutOfRangeValuesIndependently() {
        assertTrue(decode(wire(BASE_WORK, MIN_SHELL_K - 0.5, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).isError(),
            "shell kelvin below " + MIN_SHELL_K + " must fail to decode");
        assertTrue(decode(wire(BASE_WORK, MAX_SHELL_K + 0.5, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).isError(),
            "shell kelvin above " + MAX_SHELL_K + " must fail to decode");
    }

    @Test
    void waterFractionRejectsDocumentedOutOfRangeValuesIndependently() {
        assertTrue(decode(wire(BASE_WORK, BASE_SHELL_K, MIN_WATER - 0.001, BASE_STEAM, BASE_DAMAGE)).isError(),
            "water fraction below " + MIN_WATER + " must fail to decode");
        assertTrue(decode(wire(BASE_WORK, BASE_SHELL_K, MAX_WATER + 0.001, BASE_STEAM, BASE_DAMAGE)).isError(),
            "water fraction above " + MAX_WATER + " must fail to decode");
    }

    @Test
    void steamRateRejectsDocumentedOutOfRangeValuesIndependently() {
        assertTrue(decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, MIN_STEAM - 0.5, BASE_DAMAGE)).isError(),
            "steam mB/s below " + MIN_STEAM + " must fail to decode");
        // The documented upper bound is Double.MAX_VALUE, so only the low side is out of range.
    }

    @Test
    void damageRejectsDocumentedOutOfRangeValuesIndependently() {
        assertTrue(decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, MIN_DAMAGE - 1)).isError(),
            "damage below " + MIN_DAMAGE + " must fail to decode");
        assertTrue(decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, MAX_DAMAGE + 1)).isError(),
            "damage above " + MAX_DAMAGE + " must fail to decode");
    }

    @Test
    void inclusiveEndpointsDecodeInControl() {
        NuclearReactorStatus workMin = decode(wire(MIN_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MIN_WORK, workMin.remainingWork());
        NuclearReactorStatus workMax = decode(wire(MAX_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MAX_WORK, workMax.remainingWork());

        NuclearReactorStatus shellMin = decode(wire(BASE_WORK, MIN_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MIN_SHELL_K, shellMin.shellKelvin());
        NuclearReactorStatus shellMax = decode(wire(BASE_WORK, MAX_SHELL_K, BASE_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MAX_SHELL_K, shellMax.shellKelvin());

        NuclearReactorStatus waterMin = decode(wire(BASE_WORK, BASE_SHELL_K, MIN_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MIN_WATER, waterMin.water());
        NuclearReactorStatus waterMax = decode(wire(BASE_WORK, BASE_SHELL_K, MAX_WATER, BASE_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MAX_WATER, waterMax.water());

        NuclearReactorStatus steamMin = decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, MIN_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MIN_STEAM, steamMin.steamMbPerSecond());
        NuclearReactorStatus steamMax = decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, MAX_STEAM, BASE_DAMAGE)).getOrThrow();
        assertEquals(MAX_STEAM, steamMax.steamMbPerSecond());

        NuclearReactorStatus damageMin = decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, MIN_DAMAGE)).getOrThrow();
        assertEquals(MIN_DAMAGE, damageMin.damage());
        NuclearReactorStatus damageMax = decode(wire(BASE_WORK, BASE_SHELL_K, BASE_WATER, BASE_STEAM, MAX_DAMAGE)).getOrThrow();
        assertEquals(MAX_DAMAGE, damageMax.damage());
    }
}
