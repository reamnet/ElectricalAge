package mods.eln.nuclear.hazard;

import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearDosimeterTextTest {
    @Test
    void availableZeroKeepsOnlyTheBoundedPointsArgument() {
        var text = NuclearDosimeterText.reading(new NuclearDetectorReading(7L, true, 0));
        var contents = assertInstanceOf(TranslatableContents.class, text.getContents());
        assertEquals("message.eln.nuclear_dosimeter.points", contents.getKey());
        assertArrayEquals(new Object[]{0}, contents.getArgs());
    }

    @Test
    void availableMaxKeepsOnlyTheBoundedPointsArgument() {
        var text = NuclearDosimeterText.reading(new NuclearDetectorReading(8L, true, NuclearDetectorReading.MAX_POINTS));
        var contents = assertInstanceOf(TranslatableContents.class, text.getContents());
        assertEquals("message.eln.nuclear_dosimeter.points", contents.getKey());
        assertArrayEquals(new Object[]{NuclearDetectorReading.MAX_POINTS}, contents.getArgs());
    }

    @Test
    void unavailableUsesTheDedicatedKeyWithoutPoints() {
        var text = NuclearDosimeterText.reading(new NuclearDetectorReading(9L, false, 0));
        var contents = assertInstanceOf(TranslatableContents.class, text.getContents());
        assertEquals("message.eln.nuclear_dosimeter.unavailable", contents.getKey());
        assertTrue(contents.getArgs().length == 0);
    }
}
