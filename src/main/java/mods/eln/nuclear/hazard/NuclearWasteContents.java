package mods.eln.nuclear.hazard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.PrimitiveCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.util.Objects;

/** The checked, independently owned stack stored by a waste locker. */
public record NuclearWasteContents(ItemStack stack) {
    public static final int VERSION = 1;
    public static final NuclearWasteContents EMPTY = new NuclearWasteContents(ItemStack.EMPTY);

    private static final Codec<Integer> SAVE_VERSION = new PrimitiveCodec<>() {
        @Override
        public <T> DataResult<Integer> read(DynamicOps<T> ops, T input) {
            return ops.getNumberValue(input).flatMap(number -> {
                try {
                    if (new BigDecimal(number.toString()).intValueExact() == VERSION) return DataResult.success(VERSION);
                } catch (ArithmeticException | NumberFormatException invalid) {
                    return DataResult.error(() -> "Invalid waste locker version: " + number);
                }
                return DataResult.error(() -> "Unknown waste locker version: " + number);
            });
        }

        @Override
        public <T> T write(DynamicOps<T> ops, Integer version) {
            return ops.createInt(version);
        }
    };

    // Decode the fields before constructing the checked value, so bad stacks become codec errors.
    private record Saved(int version, ItemStack stack) {
        private static final Codec<Saved> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            SAVE_VERSION.fieldOf("version").forGetter(Saved::version),
            ItemStack.OPTIONAL_CODEC.fieldOf("stack").forGetter(Saved::stack)
        ).apply(instance, Saved::new));
    }

    public static final Codec<NuclearWasteContents> CODEC = Saved.CODEC.comapFlatMap(
        saved -> valid(saved.stack)
            ? DataResult.success(new NuclearWasteContents(saved.stack))
            : DataResult.error(() -> "Invalid stored spent assembly"),
        contents -> new Saved(VERSION, contents.stack));

    public NuclearWasteContents {
        Objects.requireNonNull(stack, "stack");
        if (!valid(stack)) throw new IllegalArgumentException("Invalid stored spent assembly");
        stack = stack.copy();
    }

    private static boolean valid(ItemStack stack) {
        return stack.isEmpty() || NuclearWasteInputs.accepts(stack);
    }

    @Override
    public ItemStack stack() {
        return stack.copy();
    }
}
