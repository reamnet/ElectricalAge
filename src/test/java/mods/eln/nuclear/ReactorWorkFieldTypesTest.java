package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Type and range rejection for the three plain scalar fields of save format 1:
 * {@code damage}, {@code residual_work} and {@code pending_spent}. Each case mutates
 * exactly one field of a fresh, valid saved tag, then checks that the loader latches
 * the disabled zero-work recovery state: no heat can be produced, the pending-spent
 * output stays false and deliberate rearming is refused.
 */
class ReactorWorkFieldTypesTest {

    private static CompoundTag freshValidTag() {
        return new NuclearReactorWork().save();
    }

    private static NuclearReactorWork loadMutated(String field, Consumer<CompoundTag> mutation) {
        CompoundTag tag = freshValidTag();
        mutation.accept(tag);
        return NuclearReactorWork.load(tag);
    }

    private static void assertDisabledRecovery(NuclearReactorWork loaded, String description) {
        assertEquals(NuclearReactorState.FAILED, loaded.state(), description);
        assertEquals(NuclearReactorWork.MAX_DAMAGE, loaded.damage(), description);
        assertEquals(0, loaded.residualWork(), description);
        assertFalse(loaded.pendingSpent(), description);
        assertTrue(loaded.charge().isEmpty(), description);
        assertEquals(0, loaded.remainingWork(), description);

        for (double water : new double[]{0.0, 0.15, 0.5, 1.0, Double.NaN}) {
            assertEquals(0, loaded.step(true, water), "no heat while loaded: " + description);
            assertEquals(0, loaded.step(false, water), "no heat while suspended: " + description);
        }
        assertEquals(NuclearReactorWork.MAX_DAMAGE, loaded.damage(), description);
        assertFalse(loaded.pendingSpent(), description);

        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            for (double water : new double[]{0.0, 0.2, 0.5, 1.0}) {
                for (boolean cooled : new boolean[]{false, true}) {
                    assertEquals(NuclearReactorWork.Start.REJECTED,
                        loaded.start(grade, water, cooled), "rearm must be refused: " + description);
                }
            }
        }
    }

    @Test
    void freshValidTagLoadsOffAndCanStillStart() {
        NuclearReactorWork loaded = NuclearReactorWork.load(freshValidTag());
        assertEquals(NuclearReactorState.OFF, loaded.state());
        assertEquals(0, loaded.damage());
        assertEquals(0, loaded.step(true, 0.2));
        assertEquals(NuclearReactorWork.Start.CONSUME_ASSEMBLY, loaded.start(1, 0.2, true));
    }

    @Test
    void wrongNbtTypesOnDamageFieldLatchRecovery() {
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putString("damage", "3")),
            "damage as StringTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putByte("damage", (byte) 3)),
            "damage as ByteTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putShort("damage", (short) 3)),
            "damage as ShortTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putLong("damage", 3L)),
            "damage as LongTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putFloat("damage", 3.0F)),
            "damage as FloatTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.putDouble("damage", 3.0D)),
            "damage as DoubleTag");
        assertDisabledRecovery(loadMutated("damage", tag -> tag.put("damage", new CompoundTag())),
            "damage as CompoundTag");
    }

    @Test
    void outOfRangeDamageValuesLatchRecovery() {
        for (int value : new int[]{-1, 101, 255, 10_000_000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertDisabledRecovery(loadMutated("damage", tag -> tag.putInt("damage", value)),
                "damage out of range: " + value);
        }
    }

    @Test
    void wrongNbtTypesOnResidualWorkFieldLatchRecovery() {
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putString("residual_work", "12")),
            "residual_work as StringTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putByte("residual_work", (byte) 12)),
            "residual_work as ByteTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putShort("residual_work", (short) 12)),
            "residual_work as ShortTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putLong("residual_work", 12L)),
            "residual_work as LongTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putFloat("residual_work", 12.0F)),
            "residual_work as FloatTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putDouble("residual_work", 12.0D)),
            "residual_work as DoubleTag");
        assertDisabledRecovery(loadMutated("residual_work", tag -> tag.put("residual_work", new CompoundTag())),
            "residual_work as CompoundTag");
    }

    @Test
    void outOfRangeResidualWorkValuesLatchRecovery() {
        for (int value : new int[]{-1, 181, 1_000, 10_000_000, Integer.MIN_VALUE, Integer.MAX_VALUE}) {
            assertDisabledRecovery(loadMutated("residual_work", tag -> tag.putInt("residual_work", value)),
                "residual_work out of range: " + value);
        }
    }

    @Test
    void wrongNbtTypesOnPendingSpentFieldLatchRecovery() {
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putInt("pending_spent", 1)),
            "pending_spent as IntTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putString("pending_spent", "true")),
            "pending_spent as StringTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putShort("pending_spent", (short) 1)),
            "pending_spent as ShortTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putLong("pending_spent", 1L)),
            "pending_spent as LongTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putFloat("pending_spent", 1.0F)),
            "pending_spent as FloatTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putDouble("pending_spent", 1.0D)),
            "pending_spent as DoubleTag");
        assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.put("pending_spent", new CompoundTag())),
            "pending_spent as CompoundTag");
    }

    @Test
    void outOfRangePendingSpentValuesLatchRecovery() {
        for (byte value : new byte[]{2, -1, 127, (byte) -128}) {
            assertDisabledRecovery(loadMutated("pending_spent", tag -> tag.putByte("pending_spent", value)),
                "pending_spent out of range: " + value);
        }
    }
}
