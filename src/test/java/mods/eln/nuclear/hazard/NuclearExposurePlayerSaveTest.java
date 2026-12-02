package mods.eln.nuclear.hazard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NuclearExposurePlayerSaveTest {
    @Test
    void nativeAttachmentValueUsesExactVersionAndPointTypes() {
        var prior = new NuclearExposure(6);
        var stored = prior.write();
        assertEquals(prior, NuclearExposure.read(stored).orElseThrow());
        var corrupt = stored.copy();
        corrupt.putString("points", "6");
        assertTrue(NuclearExposure.read(corrupt).isEmpty());
        var unknown = stored.copy();
        unknown.putInt("version", 2);
        assertTrue(NuclearExposure.read(unknown).isEmpty());
        assertEquals(prior, NuclearExposure.read(stored).orElseThrow());
    }
}
