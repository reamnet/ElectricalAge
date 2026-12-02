package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearHazardCapsTest {
    @Test
    void existingScoreAndIncomingPointsClampToConfiguredCap() {
        var capped = new NuclearHazardSettings(true, true, 20, 1, 0);
        assertEquals(1, NuclearHazards.nextExposure(new NuclearExposure(50), 1000, new NuclearProtection(0), capped).points());
        assertEquals(1, NuclearHazards.nextExposure(new NuclearExposure(50), 0, new NuclearProtection(6), capped).points());
        assertEquals(0, NuclearHazards.nextExposure(new NuclearExposure(0), 6, new NuclearProtection(6), capped).points());
        assertEquals(1, NuclearHazards.nextExposure(new NuclearExposure(0), 6, new NuclearProtection(5), capped).points());
    }
}
