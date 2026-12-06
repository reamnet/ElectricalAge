package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class NuclearSandboxSequenceTest {
    @Test
    void explicitProgressVisitsEveryStageAndTerminalIsDeliveredOnceAcrossReload() {
        var event = new NuclearSandboxSequence();
        var stages = EnumSet.of(event.stage());
        assertFalse(event.tick(true, true));
        assertFalse(event.setIntensity(-1));
        assertFalse(event.setIntensity(101));
        assertTrue(event.setIntensity(25));
        int deliveries = 0;
        for (int tick = 0; tick < 400; tick++) {
            if (event.tick(true, true)) deliveries++;
            stages.add(event.stage());
            event = NuclearSandboxSequence.load(event.save(), event.stage() == NuclearSandboxSequence.Stage.TERMINAL);
        }
        assertEquals(EnumSet.allOf(NuclearSandboxSequence.Stage.class), stages);
        assertEquals(1, deliveries);
        assertEquals(100, event.percent());
        assertEquals(0, event.intensity());
        assertFalse(event.setIntensity(100));
    }

    @Test
    void disabledFeaturesAndZeroIntensityHoldTheClockBeforeMeltdown() {
        var event = new NuclearSandboxSequence();
        assertTrue(event.setIntensity(100));
        for (int tick = 0; tick < 200; tick++) assertFalse(event.tick(false, true));
        assertEquals(1, event.percent());
        for (int tick = 0; tick < 200; tick++) assertFalse(event.tick(true, false));
        assertEquals(NuclearSandboxSequence.Stage.CRITICAL, event.stage());
        assertEquals(84, event.percent());
        assertTrue(event.setIntensity(0));
        assertFalse(event.tick(true, true));
        assertEquals(84, event.percent());
        assertTrue(event.setIntensity(100));
        assertFalse(event.tick(true, true));
        assertEquals(NuclearSandboxSequence.Stage.MELTDOWN, event.stage());
        assertFalse(event.setIntensity(0));
    }

    @Test
    void malformedProgressCannotInventATerminalEventAndLegacyFailureStaysTerminal() {
        var tag = new CompoundTag();
        tag.putInt("progress", Integer.MAX_VALUE);
        tag.putInt("intensity", Integer.MIN_VALUE);
        var event = NuclearSandboxSequence.load(tag, false);
        assertEquals(NuclearSandboxSequence.Stage.NORMAL, event.stage());
        assertFalse(event.tick(false, true));
        var legacy = NuclearSandboxSequence.load(new CompoundTag(), true);
        assertFalse(legacy.tick(true, true));
        assertEquals(NuclearSandboxSequence.Stage.TERMINAL, legacy.stage());
    }
}
