package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearVestRatingTest {
    @Test
    void protectionCoversSixPointsAndLeavesTheExcess() {
        assertEquals(6, NuclearHazards.GEAR_POINTS);
        var rating = new NuclearProtection(NuclearHazards.GEAR_POINTS);
        assertEquals(0, rating.apply(4));
        assertEquals(0, rating.apply(6));
        assertEquals(1, rating.apply(7));
        assertEquals(6, new NuclearProtection(0).apply(6));
    }
}
