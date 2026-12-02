package mods.eln.nuclear.hazard;

import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.InteractionResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the dosimeter adapter's pure mode/cooldown decision without stubbing any native registry. */
class NuclearDosimeterUseTest {
    @Test
    void aFreshSampleSucceedsAndPresentsTheAvailableReading() {
        var decision = NuclearDosimeterItem.decide(false, () -> new NuclearDetectorReading(100L, true, 4));
        assertFalse(decision.blocked());
        assertEquals(InteractionResult.SUCCESS, decision.result());
        var contents = assertInstanceOf(TranslatableContents.class, decision.message().getContents());
        assertEquals(NuclearDosimeterText.AVAILABLE_KEY, contents.getKey());
        assertArrayEquals(new Object[]{4}, contents.getArgs());
    }

    @Test
    void aDisabledAdapterReportsUnavailableInsteadOfPoints() {
        var decision = NuclearDosimeterItem.decide(false, () -> new NuclearDetectorReading(101L, false, 0));
        assertFalse(decision.blocked());
        assertEquals(InteractionResult.SUCCESS, decision.result());
        var contents = assertInstanceOf(TranslatableContents.class, decision.message().getContents());
        assertEquals(NuclearDosimeterText.UNAVAILABLE_KEY, contents.getKey());
        assertTrue(contents.getArgs().length == 0);
    }

    @Test
    void aSampleInsideTheCooldownIsGatedWithoutAnyPresentation() {
        var decision = NuclearDosimeterItem.decide(true, () -> org.junit.jupiter.api.Assertions.fail("Cooldown must prevent sampling"));
        assertTrue(decision.blocked());
        assertEquals(InteractionResult.PASS, decision.result());
        assertEquals("", decision.message().getString());
    }

    @Test
    void theCooldownIsTheDocumentedTwentyTicks() {
        assertEquals(20, NuclearDosimeterItem.SAMPLE_COOLDOWN_TICKS);
    }
}
