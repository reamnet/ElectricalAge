package mods.eln.nuclear;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Arming boundary at each grade's exact minimum water level, tested against the
 * server-owned work ledger contract in {@link NuclearReactorWork}.
 */
class ReactorArmingThresholdTest {

    @Test
    void rejectsNearestRepresentableWaterBelowThresholdAndArmsAtEqualityForEveryGrade() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            double minimum = NuclearReactorWork.minimumWater(grade);
            double oneBelow = Math.nextDown(minimum);
            assertTrue(oneBelow < minimum);
            assertNotEquals(minimum, oneBelow);
            assertEquals(NuclearReactorWork.Start.REJECTED,
                new NuclearReactorWork().start(grade, oneBelow, true));
            assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY,
                new NuclearReactorWork().start(grade, minimum, true));
        }
    }

    @Test
    void minimumWaterThresholdsIncreaseWithGrade() {
        for (int grade = NuclearGrade.BASE; grade < NuclearGrade.MAX; grade++) {
            assertTrue(NuclearReactorWork.minimumWater(grade + 1) > NuclearReactorWork.minimumWater(grade),
                "Grade " + (grade + 1) + " must demand more water than grade " + grade);
        }
    }

    @Test
    void minimumWaterRejectsGradesOutsideTheInstalledRange() {
        for (int invalid : new int[] {NuclearGrade.BASE - 1, -1, NuclearGrade.MAX + 1, 4,
            Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> NuclearReactorWork.minimumWater(invalid));
        }
    }
}
