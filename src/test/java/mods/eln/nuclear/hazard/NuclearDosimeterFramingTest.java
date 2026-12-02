package mods.eln.nuclear.hazard;

import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearDosimeterFramingTest {
    @Test
    void availableAndUnavailableUseTheSameThirteenByteFormat() {
        for (var reading : new NuclearDetectorReading[]{
            new NuclearDetectorReading(55, true, 42), new NuclearDetectorReading(55, false, 0)}) {
            var buf = Unpooled.buffer();
            try {
                NuclearDetectorReading.STREAM_CODEC.encode(buf, reading);
                assertEquals(13, buf.readableBytes());
                assertEquals(55, buf.readLong());
                assertEquals(reading.available(), buf.readBoolean());
                assertEquals(reading.points(), buf.readInt());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void independentlyRejectsShortTickAvailabilityAndPoints() {
        for (int length : new int[]{7, 8, 12}) {
            var buf = Unpooled.buffer(length, length);
            try {
                buf.writeZero(length);
                assertThrows(IndexOutOfBoundsException.class, () -> NuclearDetectorReading.STREAM_CODEC.decode(buf));
            } finally {
                buf.release();
            }
        }
    }
}
