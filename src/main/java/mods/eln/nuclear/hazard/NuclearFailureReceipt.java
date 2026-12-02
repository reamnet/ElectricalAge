package mods.eln.nuclear.hazard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mods.eln.nuclear.NuclearReactorBinding;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/**
 * One stable receipt for a fictional reactor failure, keyed by the reactor UUID and the
 * game tick that latched it. The game clock is the only timebase; the receipt carries no
 * world state and Sol alone applies any loaded-only consequence.
 */
public record NuclearFailureReceipt(NuclearReactorBinding binding, long occurredAt) {
    // Validate the encoded number before narrowing. Codec.LONG can coerce fractional or oversized input.
    private static final Codec<Long> GAME_TICK = new PrimitiveCodec<Long>() {
        @Override
        public <T> DataResult<Long> read(DynamicOps<T> ops, T input) {
            return ops.getNumberValue(input).flatMap(number -> {
                try {
                    return DataResult.success(new BigDecimal(number.toString()).longValueExact());
                } catch (ArithmeticException | NumberFormatException invalid) {
                    return DataResult.error(() -> "Failure tick must be a whole long: " + number);
                }
            });
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Long value) {
            return ops.createLong(value);
        }
    }.validate(tick -> tick >= 0 ? DataResult.success(tick)
        : DataResult.error(() -> "Failure tick must be nonnegative: " + tick));

    public static final Codec<NuclearFailureReceipt> CODEC = RecordCodecBuilder.create(i -> i.group(
        NuclearReactorBinding.CODEC.fieldOf("binding").forGetter(NuclearFailureReceipt::binding),
        GAME_TICK.fieldOf("occurred_at").forGetter(NuclearFailureReceipt::occurredAt)
    ).apply(i, NuclearFailureReceipt::new));

    public NuclearFailureReceipt {
        binding = Objects.requireNonNull(binding, "binding");
        if (occurredAt < 0L) {
            throw new IllegalArgumentException("occurredAt must be a nonnegative game tick, got " + occurredAt);
        }
    }

    /** The reactor UUID this receipt is keyed by; a repaired or reloaded controller cannot emit a second one. */
    public UUID eventId() {
        return binding.identity();
    }
}
