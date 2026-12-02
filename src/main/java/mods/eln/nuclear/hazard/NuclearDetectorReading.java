package mods.eln.nuclear.hazard;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A read-only detector sample for presentation: a nonnegative server tick,
 * an explicit availability flag and a bounded invented game score.
 * Unavailable samples carry zero points; codecs are independent of channel registration.
 */
public record NuclearDetectorReading(long sampledAt, boolean available, int points) {
    public static final int MIN_POINTS = 0;
    public static final int MAX_POINTS = 1000;

    public NuclearDetectorReading {
        if (sampledAt < 0) {
            throw new IllegalArgumentException("Detector sample tick must be nonnegative: " + sampledAt);
        }
        if (points < MIN_POINTS || points > MAX_POINTS) {
            throw new IllegalArgumentException("Detector points must be between " + MIN_POINTS + " and " + MAX_POINTS + ": " + points);
        }
        if (!available && points != 0) {
            throw new IllegalArgumentException("Unavailable detector samples must carry zero points: " + points);
        }
    }

    public static final StreamCodec<ByteBuf, NuclearDetectorReading> STREAM_CODEC = StreamCodec.of(
        (buf, value) -> {
            buf.writeLong(value.sampledAt());
            buf.writeBoolean(value.available());
            buf.writeInt(value.points());
        },
        buf -> new NuclearDetectorReading(buf.readLong(), buf.readBoolean(), buf.readInt()));
}
