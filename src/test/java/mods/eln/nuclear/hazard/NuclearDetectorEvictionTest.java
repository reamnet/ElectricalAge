package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearDetectorEvictionTest {
    @Test
    void loadedZeroAndUnloadedZeroAreDistinct() {
        var loaded = new NuclearDetectorReading(5, true, 0);
        var absent = new NuclearDetectorReading(5, false, 0);
        assertNotEquals(loaded, absent);
        assertEquals(0, absent.points());
        assertThrows(IllegalArgumentException.class, () -> new NuclearDetectorReading(5, false, 1));
    }
}
