package mods.eln.nuclear.hazard;

import mods.eln.nuclear.NuclearLang;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NuclearEquipmentLanguageTest {
    @Test
    void equipmentNamesAndBothMessagesHaveTheExpectedPlaceholders() {
        var keys = List.of("item.eln.nuclear_dosimeter", "item.eln.nuclear_protective_vest",
            "block.eln.nuclear_waste_locker", "container.eln.nuclear_waste_locker",
            NuclearDosimeterText.AVAILABLE_KEY, NuclearDosimeterText.UNAVAILABLE_KEY);
        for (String key : keys) {
            String value = NuclearLang.EN_US.get(key);
            assertNotNull(value, key);
            assertFalse(value.isBlank(), key);
            long expected = key.equals(NuclearDosimeterText.AVAILABLE_KEY) ? 1 : 0;
            assertEquals(expected, value.chars().filter(c -> c == '%').count(), key);
        }
        assertTrue(NuclearLang.EN_US.get(NuclearDosimeterText.AVAILABLE_KEY).contains("%s points"));
    }
}
