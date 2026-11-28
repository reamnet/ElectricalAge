package mods.eln.nuclear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.PrimitiveCodec;
import io.netty.buffer.ByteBuf;
import mods.eln.Eln;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.math.BigDecimal;
import java.util.OptionalInt;

/** The dimensionless game grade on a graded nuclear material stack. */
public final class NuclearGrade {
    public static final int BASE = 1;
    public static final int MAX = 3;

    // Codec.INT narrows fractional JSON numbers before checking the range.
    static final Codec<Integer> CODEC = new PrimitiveCodec<Integer>() {
        @Override
        public <T> DataResult<Integer> read(DynamicOps<T> ops, T input) {
            return ops.getNumberValue(input).flatMap(number -> {
                try {
                    return DataResult.success(new BigDecimal(number.toString()).intValueExact());
                } catch (ArithmeticException | NumberFormatException invalid) {
                    return DataResult.error(() -> "Nuclear grade must be a whole number in range: " + number);
                }
            });
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Integer grade) {
            return ops.createInt(grade);
        }
    }.validate(grade -> valid(grade) ? DataResult.success(grade)
        : DataResult.error(() -> "Nuclear grade must be between " + BASE + " and " + MAX + ": " + grade));
    static final StreamCodec<ByteBuf, Integer> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Eln.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> COMPONENT =
        COMPONENTS.registerComponentType("nuclear_grade", builder -> builder.persistent(CODEC).networkSynchronized(STREAM_CODEC));

    private NuclearGrade() {
    }

    static void register(IEventBus bus) {
        COMPONENTS.register(bus);
    }

    /** Empty for ungraded stacks or data that cannot describe a valid grade. */
    public static OptionalInt read(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof NuclearMaterialItem item) || !item.isGraded()) {
            return OptionalInt.empty();
        }
        Integer grade = stack.get(COMPONENT.get());
        if (grade == null || !valid(grade)) {
            return OptionalInt.empty();
        }
        return OptionalInt.of(grade);
    }

    private static boolean valid(int grade) {
        return grade >= BASE && grade <= MAX;
    }
}
