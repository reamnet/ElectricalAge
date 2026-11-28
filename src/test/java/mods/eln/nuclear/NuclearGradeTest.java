package mods.eln.nuclear;

import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.ByteBufCodecs;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearGradeTest {
    @Test
    void persistentCodecAcceptsOnlyWholeGradesInRange() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            var encoded = NuclearGrade.CODEC.encodeStart(JsonOps.INSTANCE, grade).getOrThrow();
            assertEquals(grade, NuclearGrade.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        }
        for (int invalid : new int[]{Integer.MIN_VALUE, 0, 4, Integer.MAX_VALUE}) {
            assertTrue(NuclearGrade.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(invalid)).isError());
            assertTrue(NuclearGrade.CODEC.encodeStart(JsonOps.INSTANCE, invalid).isError());
        }
        assertTrue(NuclearGrade.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive("high")).isError());
        assertTrue(NuclearGrade.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(1.5)).isError());
        var nearInteger = new JsonPrimitive(new BigDecimal("1.00000000000000000001"));
        assertTrue(NuclearGrade.CODEC.parse(JsonOps.INSTANCE, nearInteger).isError());
    }

    @Test
    void streamCodecRoundTripsAndRejectsInvalidGrades() {
        var buffer = Unpooled.buffer();
        try {
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                NuclearGrade.STREAM_CODEC.encode(buffer, grade);
                assertEquals(grade, NuclearGrade.STREAM_CODEC.decode(buffer));
            }
            ByteBufCodecs.fromCodec(Codec.INT).encode(buffer, NuclearGrade.MAX + 1);
            assertThrows(DecoderException.class, () -> NuclearGrade.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
