package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearWasteReleaseTest {
    @Test
    void emptyChamberDrainsSilentlyAndCannotEmitAgain() {
        var bin = new NuclearWasteBin(() -> false, () -> fail("Removal must not publish inventory"));
        assertTrue(bin.takeForRelease().isEmpty());
        assertTrue(bin.takeForRelease().isEmpty());
    }
}
