package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import mods.eln.nuclear.hazard.NuclearSandboxSequence.Stage;

/** Quantized operator readings, sampled on the server from the reactor and its native fluid device. */
record NuclearInstrumentation(boolean available, NuclearOperation.Mode mode, NuclearOperation.Mode selected,
                              NuclearOperation.Trip trip, int demand, int limit, int work, int maximumWork,
                              int positions, int targets, int grade, int charge, int water, int temperature,
                              int pressure, int steam, int coolant, int stability, int damage, int alarms, int acknowledged,
                              int flags, int auxiliary, int auxiliarySignal, long totalWork, NuclearDiagnostics diagnostics,
                              NuclearFuelTelemetry fuel, Stage sandboxStage, int sandboxProgress, int sandboxIntensity, int sandboxEffects,
                              NuclearGeneration generation) {
    static final int FUEL_LOADING = 1;
    static final int WASTE_EXTRACTION = 2;
    static final int FUEL_PRESENT = 4;
    static final int WASTE_ROOM = 8;
    static final int WATER_READY = 16;
    static final int READY = 32;
    static final int CAN_RESET = 64;
    static final int EMERGENCY = 128;
    static final int STEAM_FLOWING = 256;
    static final int AUTO_REFUEL = 512;
    static final int OPERATING_PERMISSION = 1024;
    static final int SANDBOX_ENABLED = 2048;
    static final NuclearInstrumentation OFFLINE = read(new CompoundTag());

    boolean has(int flag) { return (flags & flag) != 0; }
    boolean manualSandbox() { return has(SANDBOX_ENABLED) && selected == NuclearOperation.Mode.MANUAL; }
    boolean failed() { return damage == NuclearReactorWork.MAX_DAMAGE; }
    int output() { return maximumWork == 0 ? 0 : work * 100 / maximumWork; }
    int position(int bank) { return NuclearOperation.bank(positions, bank); }
    int target(int bank) { return NuclearOperation.bank(targets, bank); }

    CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("available", available);
        tag.putInt("mode", mode.ordinal());
        tag.putInt("selected", selected.ordinal());
        tag.putInt("trip", trip.ordinal());
        tag.putInt("demand", demand);
        tag.putInt("limit", limit);
        tag.putInt("work", work);
        tag.putInt("maximum_work", maximumWork);
        tag.putInt("positions", positions);
        tag.putInt("targets", targets);
        tag.putInt("grade", grade);
        tag.putInt("charge", charge);
        tag.putInt("water", water);
        tag.putInt("temperature", temperature);
        tag.putInt("pressure", pressure);
        tag.putInt("steam", steam);
        tag.putInt("coolant", coolant);
        tag.putInt("stability", stability);
        tag.putInt("damage", damage);
        tag.putInt("alarms", alarms);
        tag.putInt("acknowledged", acknowledged);
        tag.putInt("flags", flags);
        tag.putInt("auxiliary", auxiliary);
        tag.putInt("auxiliary_signal", auxiliarySignal);
        tag.putLong("total_work", totalWork);
        tag.put("diagnostics", diagnostics.write());
        tag.put("fuel", fuel.write());
        tag.putInt("sandbox_stage", sandboxStage.ordinal());
        tag.putInt("sandbox_progress", sandboxProgress);
        tag.putInt("sandbox_intensity", sandboxIntensity);
        tag.putInt("sandbox_effects", sandboxEffects);
        tag.put("generation", generation.write());
        return tag;
    }

    static NuclearInstrumentation read(CompoundTag tag) {
        return new NuclearInstrumentation(tag.getBooleanOr("available", false),
            at(NuclearOperation.Mode.values(), tag, "mode"), at(NuclearOperation.Mode.values(), tag, "selected"),
            at(NuclearOperation.Trip.values(), tag, "trip"),
            tag.getIntOr("demand", 0), tag.getIntOr("limit", 0), tag.getIntOr("work", 0),
            tag.getIntOr("maximum_work", 0), tag.getIntOr("positions", 0), tag.getIntOr("targets", 0),
            tag.getIntOr("grade", 0), tag.getIntOr("charge", 0), tag.getIntOr("water", 0),
            tag.getIntOr("temperature", 0), tag.getIntOr("pressure", 0), tag.getIntOr("steam", 0),
            tag.getIntOr("coolant", 0), tag.getIntOr("stability", 0), tag.getIntOr("damage", 0), tag.getIntOr("alarms", 0),
            tag.getIntOr("acknowledged", 0), tag.getIntOr("flags", 0), tag.getIntOr("auxiliary", 0),
            tag.getIntOr("auxiliary_signal", 0), tag.getLongOr("total_work", 0),
            tag.getCompound("diagnostics").map(NuclearDiagnostics::read).orElse(NuclearDiagnostics.OFFLINE),
            tag.getCompound("fuel").map(NuclearFuelTelemetry::read).orElse(NuclearFuelTelemetry.OFFLINE),
            at(Stage.values(), tag, "sandbox_stage"), tag.getIntOr("sandbox_progress", 0),
            tag.getIntOr("sandbox_intensity", 0), tag.getIntOr("sandbox_effects", 0),
            tag.getCompound("generation").map(NuclearGeneration::read).orElse(NuclearGeneration.OFFLINE));
    }

    private static <T> T at(T[] values, CompoundTag tag, String key) {
        return values[Math.clamp(tag.getIntOr(key, 0), 0, values.length - 1)];
    }
}
