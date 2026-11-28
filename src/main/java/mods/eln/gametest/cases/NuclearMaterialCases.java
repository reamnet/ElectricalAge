package mods.eln.gametest.cases;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;

public final class NuclearMaterialCases {
    private NuclearMaterialCases() {
    }

    public static void addTo(List<TestCase> cases) {
        cases.add(new ReferenceConcentrate());
    }

    private static final class ReferenceConcentrate implements TestCase {
        public String id() {
            return "nuclear_reference_concentrate";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();
            var dust = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "tungsten_dust"));
            var grid = CraftingInput.of(3, 1, List.of(new ItemStack(dust), new ItemStack(Items.AMETHYST_SHARD),
                new ItemStack(Items.REDSTONE)));
            var recipe = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level);
            var result = recipe.map(holder -> holder.value().assemble(grid)).orElse(ItemStack.EMPTY);
            ctx.check("crafting yields one base-grade concentrate",
                result.is(NuclearContent.CONCENTRATE.get()) && result.getCount() == 1
                    && NuclearGrade.read(result).orElse(0) == NuclearGrade.BASE, result.toString());
            ctx.check("default stack uses the existing clay ball item model",
                Identifier.withDefaultNamespace("clay_ball").equals(result.get(DataComponents.ITEM_MODEL)), result.toString());

            var incomplete = CraftingInput.of(2, 1, List.of(new ItemStack(dust), new ItemStack(Items.AMETHYST_SHARD)));
            ctx.check("incomplete input has no recipe",
                level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, incomplete, level).isEmpty(), incomplete.toString());

            var original = NuclearContent.CONCENTRATE.toStack();
            var upgraded = original.copy();
            upgraded.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            ctx.check("different grades cannot stack", !ItemStack.isSameItemSameComponents(original, upgraded), "");
            var ingredientOps = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
            var baseGradeInput = Ingredient.CODEC.parse(ingredientOps, JsonParser.parseString("""
                {
                  "neoforge:ingredient_type": "neoforge:components",
                  "items": "eln:nuclear_concentrate",
                  "components": {"eln:nuclear_grade": 1}
                }
                """)).getOrThrow();
            ctx.check("the forming ingredient decodes and matches only its grade",
                baseGradeInput.test(original) && !baseGradeInput.test(upgraded), "");
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var saved = ItemStack.CODEC.encodeStart(ops, upgraded).getOrThrow();
            var restored = ItemStack.CODEC.parse(ops, saved).getOrThrow();
            ctx.check("save round trip retains upgraded grade", ItemStack.matches(upgraded, restored)
                && NuclearGrade.read(restored).orElse(0) == NuclearGrade.MAX, saved.toString());

            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                ItemStack.STREAM_CODEC.encode(buffer, upgraded);
                var synced = ItemStack.STREAM_CODEC.decode(buffer);
                ctx.check("network round trip retains upgraded grade", ItemStack.matches(upgraded, synced)
                    && NuclearGrade.read(synced).orElse(0) == NuclearGrade.MAX, synced.toString());
            } finally {
                buffer.release();
            }

            original.remove(NuclearGrade.COMPONENT.get());
            var ungradedSave = ItemStack.CODEC.encodeStart(ops, original).getOrThrow();
            var ungradedReload = ItemStack.CODEC.parse(ops, ungradedSave).getOrThrow();
            ctx.check("an explicitly removed grade stays unusable after reload",
                NuclearGrade.read(ungradedReload).isEmpty() && !baseGradeInput.test(ungradedReload), "");
            var impostor = new ItemStack(Items.CLAY_BALL);
            impostor.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            ctx.check("an ordinary item cannot become nuclear fuel through components",
                NuclearGrade.read(impostor).isEmpty(), "");
        }
    }
}
