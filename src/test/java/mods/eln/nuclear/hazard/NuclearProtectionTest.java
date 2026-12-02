package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NuclearProtectionTest {
    @Test
    void zeroIncomingLeavesZeroExposure() {
        assertEquals(0, new NuclearProtection(0).apply(0));
        assertEquals(0, new NuclearProtection(750).apply(0));
    }

    @Test
    void noEquipmentPassesTheWholeSampleThrough() {
        assertEquals(750, new NuclearProtection(0).apply(750));
        assertEquals(1000, new NuclearProtection(0).apply(1000));
    }

    @Test
    void partialProtectionRemovesOnlyTheRating() {
        assertEquals(350, new NuclearProtection(400).apply(750));
    }

    @Test
    void exactMatchLeavesNoExposure() {
        assertEquals(0, new NuclearProtection(500).apply(500));
    }

    @Test
    void strongerRatingThanSampleSaturatesAtZero() {
        assertEquals(0, new NuclearProtection(1000).apply(600));
        assertEquals(0, new NuclearProtection(800).apply(1));
    }

    @Test
    void constructorAcceptsDomainBoundaries() {
        assertEquals(0, new NuclearProtection(0).rating());
        assertEquals(1000, new NuclearProtection(1000).rating());
    }

    @Test
    void constructorRejectsRatingsOutsideDomain() {
        for (int invalid : new int[]{-1, 1001, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> new NuclearProtection(invalid));
        }
    }

    @Test
    void applyRejectsIncomingSamplesOutsideDomain() {
        NuclearProtection protection = new NuclearProtection(250);
        for (int invalid : new int[]{-1, 1001, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> protection.apply(invalid));
        }
    }
}
