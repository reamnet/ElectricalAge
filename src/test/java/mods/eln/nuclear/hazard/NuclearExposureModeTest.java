package mods.eln.nuclear.hazard;

import net.minecraft.world.level.GameType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearExposureModeTest {
    @Test
    void acceptsOnlySurvivalAndAdventure() {
        assertTrue(NuclearHazards.acceptsExposure(GameType.SURVIVAL));
        assertTrue(NuclearHazards.acceptsExposure(GameType.ADVENTURE));
        assertFalse(NuclearHazards.acceptsExposure(GameType.CREATIVE));
        assertFalse(NuclearHazards.acceptsExposure(GameType.SPECTATOR));
    }
}
