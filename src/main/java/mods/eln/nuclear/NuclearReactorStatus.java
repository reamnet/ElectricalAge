package mods.eln.nuclear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.Objects;

/** Snapshot shared by tracking clients and external read-only consumers. */
public record NuclearReactorStatus(boolean formed, boolean available, NuclearReactorState state,
                                   int remainingWork, double shellKelvin, double water,
                                   double steamMbPerSecond, int damage) {
    public static final int TELEMETRY_INTERVAL = 10;
    static final double MAX_SHELL_K = 20_000;
    private static final Codec<NuclearReactorState> STATE = Codec.STRING.comapFlatMap(
        name -> NuclearReactorState.parseSavedName(name).map(DataResult::success)
            .orElseGet(() -> DataResult.error(() -> "Unknown reactor state " + name)),
        NuclearReactorState::name);

    public static final Codec<NuclearReactorStatus> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.BOOL.fieldOf("formed").forGetter(NuclearReactorStatus::formed),
        Codec.BOOL.fieldOf("available").forGetter(NuclearReactorStatus::available),
        STATE.fieldOf("state").forGetter(NuclearReactorStatus::state),
        Codec.intRange(0, NuclearGrade.MAX * NuclearReactorWork.WORK_PER_GRADE)
            .fieldOf("work").forGetter(NuclearReactorStatus::remainingWork),
        Codec.doubleRange(0, MAX_SHELL_K).fieldOf("shell_k").forGetter(NuclearReactorStatus::shellKelvin),
        Codec.doubleRange(0, 1).fieldOf("water").forGetter(NuclearReactorStatus::water),
        Codec.doubleRange(0, Double.MAX_VALUE).fieldOf("steam_mb_s").forGetter(NuclearReactorStatus::steamMbPerSecond),
        Codec.intRange(0, NuclearReactorWork.MAX_DAMAGE).fieldOf("damage").forGetter(NuclearReactorStatus::damage)
    ).apply(i, NuclearReactorStatus::new));

    public NuclearReactorStatus {
        Objects.requireNonNull(state);
        available &= formed;
        if (!available) {
            remainingWork = 0;
            shellKelvin = 0;
            water = 0;
            steamMbPerSecond = 0;
            damage = 0;
        }
    }

    public static NuclearReactorStatus unavailable(boolean formed, NuclearReactorState state) {
        return new NuclearReactorStatus(formed, false, state, 0, 0, 0, 0, 0);
    }

    public boolean sameFlags(NuclearReactorStatus other) {
        return formed == other.formed && available == other.available && state == other.state;
    }

    NuclearReactorStatus withFlags(NuclearReactorStatus current) {
        return new NuclearReactorStatus(current.formed, current.available, current.state,
            remainingWork, shellKelvin, water, steamMbPerSecond, damage);
    }
}
