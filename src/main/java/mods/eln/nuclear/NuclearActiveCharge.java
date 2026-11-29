package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;

import java.util.Optional;

/**
 * The immutable active charge saved by the later reactor controller: a
 * checked grade and the remaining positive integer game work units.
 *
 * <p>Serialization uses exact NBT integer fields {@code grade} and
 * {@code remaining_work} in the active charge compound. Any absent or
 * corrupt data yields an empty {@link Optional}.
 */
public final class NuclearActiveCharge {
    static final String GRADE = "grade";
    static final String REMAINING_WORK = "remaining_work";

    private final int grade;
    private final int remainingWork;

    /**
     * @throws IllegalArgumentException when the grade is not a checked grade
     *     or the remaining work is not a positive integer
     */
    public NuclearActiveCharge(int grade, int remainingWork) {
        if (grade < NuclearGrade.BASE || grade > NuclearGrade.MAX) {
            throw new IllegalArgumentException(
                "Nuclear active charge grade must be between " + NuclearGrade.BASE + " and "
                    + NuclearGrade.MAX + ": " + grade);
        }
        if (remainingWork <= 0) {
            throw new IllegalArgumentException(
                "Nuclear active charge remaining work must be positive: " + remainingWork);
        }
        this.grade = grade;
        this.remainingWork = remainingWork;
    }

    public int grade() {
        return grade;
    }

    public int remainingWork() {
        return remainingWork;
    }

    /** Writes the exact integer fields {@code grade} and {@code remaining_work}. */
    public void write(CompoundTag tag) {
        tag.putInt(GRADE, grade);
        tag.putInt(REMAINING_WORK, remainingWork);
    }

    /**
     * Reads an active charge from the exact integer fields {@code grade} and
     * {@code remaining_work}. A null compound, a missing field, a wrong NBT
     * type, an unchecked grade or nonpositive work returns an empty
     * {@link Optional}.
     */
    public static Optional<NuclearActiveCharge> read(CompoundTag tag) {
        if (tag == null) {
            return Optional.empty();
        }
        Tag grade = tag.get(GRADE);
        Tag remainingWork = tag.get(REMAINING_WORK);
        if (!(grade instanceof IntTag gradeTag) || !(remainingWork instanceof IntTag workTag)) {
            return Optional.empty();
        }
        int gradeValue = gradeTag.value();
        int remainingWorkValue = workTag.value();
        if (gradeValue < NuclearGrade.BASE || gradeValue > NuclearGrade.MAX || remainingWorkValue <= 0) {
            return Optional.empty();
        }
        return Optional.of(new NuclearActiveCharge(gradeValue, remainingWorkValue));
    }
}
