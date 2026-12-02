package mods.eln.nuclear.hazard;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NuclearDetectorReadingTest {
    @Test
    void streamCodecRoundTripsBothValidStates() {
        var available = new NuclearDetectorReading(42L, true, 375);
        var unavailable = new NuclearDetectorReading(0L, false, 0);
        var buffer = Unpooled.buffer();
        try {
            NuclearDetectorReading.STREAM_CODEC.encode(buffer, available);
            assertEquals(available, NuclearDetectorReading.STREAM_CODEC.decode(buffer));
            NuclearDetectorReading.STREAM_CODEC.encode(buffer, unavailable);
            assertEquals(unavailable, NuclearDetectorReading.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }

    @Test
    void boundariesStayInsideTheValidDomain() {
        assertEquals(0, new NuclearDetectorReading(0, true, NuclearDetectorReading.MIN_POINTS).points());
        assertEquals(1000, new NuclearDetectorReading(12, true, NuclearDetectorReading.MAX_POINTS).points());
    }

    @Test
    void decoderRejectsANegativeSampleTick() {
        assertThrows(IllegalArgumentException.class, () -> decodeRaw(-1L, true, 10));
    }

    @Test
    void decoderRejectsPointsAboveTheBoundedScore() {
        assertThrows(IllegalArgumentException.class, () -> decodeRaw(100L, true, NuclearDetectorReading.MAX_POINTS + 1));
    }

    @Test
    void decoderRejectsNegativePoints() {
        assertThrows(IllegalArgumentException.class, () -> decodeRaw(100L, true, -1));
    }

    @Test
    void decoderRejectsUnavailableSamplesCarryingPoints() {
        assertThrows(IllegalArgumentException.class, () -> decodeRaw(100L, false, 5));
    }

    private static NuclearDetectorReading decodeRaw(long sampledAt, boolean available, int points) {
        var buffer = Unpooled.buffer();
        try {
            buffer.writeLong(sampledAt);
            buffer.writeBoolean(available);
            buffer.writeInt(points);
            return NuclearDetectorReading.STREAM_CODEC.decode(buffer);
        } finally {
            buffer.release();
        }
    }
}
