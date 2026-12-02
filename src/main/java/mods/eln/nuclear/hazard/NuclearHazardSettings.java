package mods.eln.nuclear.hazard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;

import java.math.BigDecimal;

/**
 * Bounded, server-applied settings for the later nuclear hazard adapter.
 *
 * <p>These are pure invented gameplay knobs: a fixed game-tick sampling
 * interval and the hard ceilings for the exposure point cap and hazard
 * marker radius. The values are validated at the value and codec boundary so
 * malformed saves or packets cannot exceed the documented ceilings. This type
 * is intentionally not wired into any NeoForge configuration; a later adapter
 * may decode it with smaller bounds of its own.
 *
 * <p>{@code intervalTicks} is bounded to {@link #INTERVAL_TICKS_MIN}..
 * {@link #INTERVAL_TICKS_MAX}, {@code pointCap} to {@link #POINT_CAP_MIN}..
 * {@link #POINT_CAP_MAX}, and {@code radiusCap} to {@link #RADIUS_CAP_MIN}..
 * {@link #RADIUS_CAP_MAX}. Both inclusive ends are valid.
 */
public record NuclearHazardSettings(boolean enabled, boolean failureMarkers, int intervalTicks,
                                    int pointCap, int radiusCap) {
    public static final int INTERVAL_TICKS_MIN = 5;
    public static final int INTERVAL_TICKS_MAX = 200;
    public static final int POINT_CAP_MIN = 1;
    public static final int POINT_CAP_MAX = NuclearExposure.MAX_POINTS;
    public static final int RADIUS_CAP_MIN = 0;
    public static final int RADIUS_CAP_MAX = NuclearHazardSource.MAX_RADIUS;

    /** The safe off-by-default settings a fresh server should start from. */
    public static final NuclearHazardSettings DEFAULT =
        new NuclearHazardSettings(false, false, 20, POINT_CAP_MAX, RADIUS_CAP_MAX);

    // Native boolean fields are canonical byte tags. NbtOps otherwise coerces other numeric tags to booleans.
    private static final Codec<Boolean> BOOLEAN = new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<Boolean> read(DynamicOps<T> ops, T input) {
            if (input instanceof Tag && !(input instanceof ByteTag tag && (tag.value() == 0 || tag.value() == 1))) {
                return DataResult.error(() -> "Expected a boolean byte tag, got " + input);
            }
            return ops.getBooleanValue(input);
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Boolean value) {
            return ops.createBoolean(value);
        }
    };

    private static final Codec<Integer> INTEGER = new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<Integer> read(DynamicOps<T> ops, T input) {
            if (input instanceof Tag && !(input instanceof IntTag)) {
                return DataResult.error(() -> "Expected an integer tag, got " + input);
            }
            return ops.getNumberValue(input).flatMap(number -> {
                try {
                    return DataResult.success(new BigDecimal(number.toString()).intValueExact());
                } catch (ArithmeticException | NumberFormatException invalid) {
                    return DataResult.error(() -> "Expected a whole integer in range, got " + number);
                }
            });
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Integer value) {
            return ops.createInt(value);
        }
    };

    public static final Codec<NuclearHazardSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
        BOOLEAN.fieldOf("enabled").forGetter(NuclearHazardSettings::enabled),
        BOOLEAN.fieldOf("failure_markers").forGetter(NuclearHazardSettings::failureMarkers),
        boundedInt(INTERVAL_TICKS_MIN, INTERVAL_TICKS_MAX)
            .fieldOf("interval_ticks").forGetter(NuclearHazardSettings::intervalTicks),
        boundedInt(POINT_CAP_MIN, POINT_CAP_MAX)
            .fieldOf("point_cap").forGetter(NuclearHazardSettings::pointCap),
        boundedInt(RADIUS_CAP_MIN, RADIUS_CAP_MAX)
            .fieldOf("radius_cap").forGetter(NuclearHazardSettings::radiusCap)
    ).apply(i, NuclearHazardSettings::new));

    private static Codec<Integer> boundedInt(int min, int max) {
        return INTEGER.validate(value -> value >= min && value <= max ? DataResult.success(value)
            : DataResult.error(() -> "Expected an integer from " + min + " to " + max + ", got " + value));
    }

    /**
     * Enforces the documented hard ceilings on direct construction so the value
     * domain holds even before any codec is applied.
     *
     * @throws IllegalArgumentException when any numeric setting is outside its
     *     inclusive bound
     */
    public NuclearHazardSettings {
        if (intervalTicks < INTERVAL_TICKS_MIN || intervalTicks > INTERVAL_TICKS_MAX) {
            throw new IllegalArgumentException(
                "Nuclear hazard interval ticks must be between " + INTERVAL_TICKS_MIN + " and "
                    + INTERVAL_TICKS_MAX + ": " + intervalTicks);
        }
        if (pointCap < POINT_CAP_MIN || pointCap > POINT_CAP_MAX) {
            throw new IllegalArgumentException(
                "Nuclear hazard point cap must be between " + POINT_CAP_MIN + " and "
                    + POINT_CAP_MAX + ": " + pointCap);
        }
        if (radiusCap < RADIUS_CAP_MIN || radiusCap > RADIUS_CAP_MAX) {
            throw new IllegalArgumentException(
                "Nuclear hazard radius cap must be between " + RADIUS_CAP_MIN + " and "
                    + RADIUS_CAP_MAX + ": " + radiusCap);
        }
    }
}
