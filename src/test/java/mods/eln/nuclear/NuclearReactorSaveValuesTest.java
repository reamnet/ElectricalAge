package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NuclearReactorSaveValuesTest {
    @Test
    void parsesOnlyTheFiveExactStableStateNames() {
        assertEquals(Optional.of(NuclearReactorState.OFF), NuclearReactorState.parseSavedName("OFF"));
        assertEquals(Optional.of(NuclearReactorState.RUNNING), NuclearReactorState.parseSavedName("RUNNING"));
        assertEquals(Optional.of(NuclearReactorState.COOLDOWN), NuclearReactorState.parseSavedName("COOLDOWN"));
        assertEquals(Optional.of(NuclearReactorState.DAMAGED), NuclearReactorState.parseSavedName("DAMAGED"));
        assertEquals(Optional.of(NuclearReactorState.FAILED), NuclearReactorState.parseSavedName("FAILED"));
        for (NuclearReactorState state : NuclearReactorState.values()) {
            assertEquals(Optional.of(state), NuclearReactorState.parseSavedName(state.name()));
        }
    }

    @Test
    void rejectsMissingLowercaseOrUnknownStateNames() {
        for (String invalid : new String[]{null, "", "off", "Off", "Running", "run", "cool-down",
            "OFF ", " FAILED", "MELTDOWN", "IDLE", "1", "OFFRUNNING"}) {
            assertTrue(NuclearReactorState.parseSavedName(invalid).isEmpty(),
                "name should not parse: " + invalid);
        }
    }

    @Test
    void roundTripsEveryCheckedGradeWithPositiveWork() {
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            for (int remainingWork : new int[]{1, 120, 80_000, Integer.MAX_VALUE}) {
                NuclearActiveCharge charge = new NuclearActiveCharge(grade, remainingWork);
                CompoundTag tag = new CompoundTag();
                charge.write(tag);
                assertTrue(tag.get(NuclearActiveCharge.GRADE) instanceof IntTag,
                    "grade must be stored as an exact NBT integer");
                assertTrue(tag.get(NuclearActiveCharge.REMAINING_WORK) instanceof IntTag,
                    "remaining_work must be stored as an exact NBT integer");
                Optional<NuclearActiveCharge> read = NuclearActiveCharge.read(tag);
                assertEquals(grade, read.get().grade());
                assertEquals(remainingWork, read.get().remainingWork());
            }
        }
    }

    @Test
    void readRejectsMissingFields() {
        assertTrue(NuclearActiveCharge.read(new CompoundTag()).isEmpty());
        assertTrue(NuclearActiveCharge.read(null).isEmpty());
        CompoundTag gradeOnly = new CompoundTag();
        gradeOnly.putInt(NuclearActiveCharge.GRADE, 1);
        assertTrue(NuclearActiveCharge.read(gradeOnly).isEmpty());
        CompoundTag workOnly = new CompoundTag();
        workOnly.putInt(NuclearActiveCharge.REMAINING_WORK, 5);
        assertTrue(NuclearActiveCharge.read(workOnly).isEmpty());
    }

    @Test
    void readRejectsWrongNbtTypes() {
        CompoundTag gradeAsString = new CompoundTag();
        gradeAsString.putString(NuclearActiveCharge.GRADE, "2");
        gradeAsString.putInt(NuclearActiveCharge.REMAINING_WORK, 5);
        assertTrue(NuclearActiveCharge.read(gradeAsString).isEmpty());

        CompoundTag gradeAsLong = new CompoundTag();
        gradeAsLong.putLong(NuclearActiveCharge.GRADE, 2L);
        gradeAsLong.putInt(NuclearActiveCharge.REMAINING_WORK, 5);
        assertTrue(NuclearActiveCharge.read(gradeAsLong).isEmpty());

        CompoundTag workAsString = new CompoundTag();
        workAsString.putInt(NuclearActiveCharge.GRADE, 2);
        workAsString.putString(NuclearActiveCharge.REMAINING_WORK, "5");
        assertTrue(NuclearActiveCharge.read(workAsString).isEmpty());

        CompoundTag workAsLong = new CompoundTag();
        workAsLong.putInt(NuclearActiveCharge.GRADE, 2);
        workAsLong.putLong(NuclearActiveCharge.REMAINING_WORK, 5L);
        assertTrue(NuclearActiveCharge.read(workAsLong).isEmpty());

        CompoundTag workAsFloat = new CompoundTag();
        workAsFloat.putInt(NuclearActiveCharge.GRADE, 2);
        workAsFloat.putFloat(NuclearActiveCharge.REMAINING_WORK, 5.0F);
        assertTrue(NuclearActiveCharge.read(workAsFloat).isEmpty());

        CompoundTag gradeAsNestedCompound = new CompoundTag();
        CompoundTag nested = new CompoundTag();
        nested.putInt("grade", 2);
        gradeAsNestedCompound.put(NuclearActiveCharge.GRADE, nested);
        gradeAsNestedCompound.putInt(NuclearActiveCharge.REMAINING_WORK, 5);
        assertTrue(NuclearActiveCharge.read(gradeAsNestedCompound).isEmpty());
    }

    @Test
    void readRejectsNonpositiveWorkAndUncheckedGrades() {
        for (int remainingWork : new int[]{0, -1, Integer.MIN_VALUE}) {
            CompoundTag tag = new CompoundTag();
            tag.putInt(NuclearActiveCharge.GRADE, 1);
            tag.putInt(NuclearActiveCharge.REMAINING_WORK, remainingWork);
            assertTrue(NuclearActiveCharge.read(tag).isEmpty(), "work should be rejected: " + remainingWork);
        }
        for (int grade : new int[]{Integer.MIN_VALUE, 0, NuclearGrade.MAX + 1, Integer.MAX_VALUE}) {
            CompoundTag tag = new CompoundTag();
            tag.putInt(NuclearActiveCharge.GRADE, grade);
            tag.putInt(NuclearActiveCharge.REMAINING_WORK, 1);
            assertTrue(NuclearActiveCharge.read(tag).isEmpty(), "grade should be rejected: " + grade);
        }
    }

    @Test
    void constructorRejectsUncheckedGradeAndNonpositiveWork() {
        for (int grade : new int[]{0, NuclearGrade.MAX + 1, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> new NuclearActiveCharge(grade, 1));
        }
        for (int remainingWork : new int[]{0, -1, Integer.MIN_VALUE}) {
            assertThrows(IllegalArgumentException.class, () -> new NuclearActiveCharge(1, remainingWork));
        }
    }
}
