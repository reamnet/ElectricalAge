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
import net.minecraft.network.chat.Component;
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
        cases.add(new FuelAssemblyGrade());
        cases.add(new RodForming());
        cases.add(new ProcessingBoundary());
        cases.add(new CentrifugeWorkCase());
        cases.add(new PoweredCentrifuge());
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
            ctx.check("default stack uses the concentrate item model",
                Identifier.fromNamespaceAndPath("eln", "nuclear_concentrate").equals(result.get(DataComponents.ITEM_MODEL)), result.toString());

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

    /** Exact-grade forming: one same-grade assembly from a single rod-plate-rod row; nothing else matches. */
    private static final class FuelAssemblyGrade implements TestCase {
        public String id() {
            return "nuclear_fuel_assembly";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();
            var plate = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "alloy_plate"));

            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var grid = CraftingInput.of(3, 1, List.of(rod(grade), new ItemStack(plate), rod(grade)));
                var result = craft(level, grid);
                ctx.check("grade " + grade + " rod-plate-rod yields exactly one grade " + grade + " assembly",
                    result.is(NuclearContent.FUEL_ASSEMBLY.get()) && result.getCount() == 1
                        && NuclearGrade.read(result).orElse(0) == grade, result.toString());
            }

            for (int first = NuclearGrade.BASE; first <= NuclearGrade.MAX; first++) {
                for (int second = NuclearGrade.BASE; second <= NuclearGrade.MAX; second++) {
                    if (first == second) {
                        continue;
                    }
                    var grid = CraftingInput.of(3, 1, List.of(rod(first), new ItemStack(plate), rod(second)));
                    ctx.check("mixed-grade rods " + first + "/" + second + " yield no assembly",
                        !craft(level, grid).is(NuclearContent.FUEL_ASSEMBLY.get()), grid.toString());
                }
            }

            var ungraded = rod(NuclearGrade.BASE);
            ungraded.remove(NuclearGrade.COMPONENT.get());
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var grid = CraftingInput.of(3, 1, List.of(rod(grade), new ItemStack(plate), ungraded));
                ctx.check("one rod without a grade yields no grade " + grade + " assembly",
                    !craft(level, grid).is(NuclearContent.FUEL_ASSEMBLY.get()), grid.toString());
            }

            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var grid = CraftingInput.of(3, 1, List.of(rod(grade), new ItemStack(plate), ItemStack.EMPTY));
                ctx.check("a missing second rod yields no assembly",
                    !craft(level, grid).is(NuclearContent.FUEL_ASSEMBLY.get()), grid.toString());
            }
        }

        private static ItemStack rod(int grade) {
            var stack = NuclearContent.FUEL_ROD.toStack();
            stack.set(NuclearGrade.COMPONENT.get(), grade);
            return stack;
        }

        private static ItemStack craft(net.minecraft.server.level.ServerLevel level, CraftingInput grid) {
            return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(holder -> holder.value().assemble(grid))
                .orElse(ItemStack.EMPTY);
        }
    }

    private static final class RodForming implements TestCase {
        public String id() {
            return "nuclear_rod_forming";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();
            var plate = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "alloy_plate"));
            var blankGrid = CraftingInput.of(2, 1, List.of(new ItemStack(plate), new ItemStack(Items.IRON_NUGGET)));
            var blankResult = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, blankGrid, level)
                .map(holder -> holder.value().assemble(blankGrid)).orElse(ItemStack.EMPTY);
            ctx.check("plate plus iron nugget yields two ungraded blanks",
                blankResult.is(NuclearContent.ROD_BLANK.get()) && blankResult.getCount() == 2
                    && !blankResult.has(NuclearGrade.COMPONENT.get()), blankResult.toString());

            for (var grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var concentrate = NuclearContent.CONCENTRATE.toStack();
                concentrate.set(NuclearGrade.COMPONENT.get(), grade);
                var grid = CraftingInput.of(2, 1, List.of(NuclearContent.ROD_BLANK.toStack(), concentrate));
                var result = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, level)
                    .map(holder -> holder.value().assemble(grid)).orElse(ItemStack.EMPTY);
                ctx.check("blank plus grade " + grade + " concentrate yields exactly one rod of that grade",
                    result.is(NuclearContent.FUEL_ROD.get()) && result.getCount() == 1
                        && NuclearGrade.read(result).orElse(0) == grade, result.toString());
            }

            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var stack = NuclearContent.CONCENTRATE.toStack();
                stack.set(NuclearGrade.COMPONENT.get(), grade);
                stack.setCount(stack.getMaxStackSize());
                var blanks = NuclearContent.ROD_BLANK.toStack();
                blanks.setCount(blanks.getMaxStackSize());
                var fullGrid = CraftingInput.of(2, 1, List.of(blanks, stack));
                var fullResult = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, fullGrid, level)
                    .map(holder -> holder.value().assemble(fullGrid)).orElse(ItemStack.EMPTY);
                ctx.check("full stacks still produce only one grade " + grade + " rod per craft",
                    fullResult.is(NuclearContent.FUEL_ROD.get()) && fullResult.getCount() == 1
                        && NuclearGrade.read(fullResult).orElse(0) == grade, fullResult.toString());

                var impostor = new ItemStack(Items.CLAY_BALL);
                impostor.set(NuclearGrade.COMPONENT.get(), grade);
                var wrongGrid = CraftingInput.of(2, 1, List.of(NuclearContent.ROD_BLANK.toStack(), impostor));
                var wrongResult = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, wrongGrid, level)
                    .map(holder -> holder.value().assemble(wrongGrid)).orElse(ItemStack.EMPTY);
                ctx.check("a grade " + grade + " component on a different item cannot form fuel",
                    !wrongResult.is(NuclearContent.FUEL_ROD.get()), wrongResult.toString());
            }

            var renamed = NuclearContent.CONCENTRATE.toStack();
            renamed.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Renamed concentrate"));
            var renamedGrid = CraftingInput.of(2, 1, List.of(NuclearContent.ROD_BLANK.toStack(), renamed));
            var renamedResult = level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, renamedGrid, level)
                .map(holder -> holder.value().assemble(renamedGrid)).orElse(ItemStack.EMPTY);
            ctx.check("a renamed valid concentrate still forms a rod",
                renamedResult.is(NuclearContent.FUEL_ROD.get()) && renamedResult.getCount() == 1
                    && NuclearGrade.read(renamedResult).orElse(0) == NuclearGrade.BASE, renamedResult.toString());

            var stripped = NuclearContent.CONCENTRATE.toStack();
            stripped.remove(NuclearGrade.COMPONENT.get());
            var strippedGrid = CraftingInput.of(2, 1, List.of(NuclearContent.ROD_BLANK.toStack(), stripped));
            ctx.check("a concentrate with the grade component removed does not form a rod",
                level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, strippedGrid, level).isEmpty(), strippedGrid.toString());

            var incomplete = CraftingInput.of(1, 1, List.of(NuclearContent.ROD_BLANK.toStack()));
            ctx.check("a blank without a matching concentrate does not form a rod",
                level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, incomplete, level).isEmpty(), incomplete.toString());
        }
    }

    private static final class ProcessingBoundary implements TestCase {
        public String id() { return "nuclear_processing_boundary"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }
        public void measure(TestContext ctx) {
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var input = NuclearContent.CONCENTRATE.toStack();
                input.set(NuclearGrade.COMPONENT.get(), grade);
                input.set(DataComponents.CUSTOM_NAME, Component.literal("sample"));
                input.setCount(3);
                var product = mods.eln.nuclear.NuclearProcessing.upgraded(input);
                if (grade == NuclearGrade.MAX) {
                    ctx.check("maximum grade cannot be upgraded", product.isEmpty(), "");
                    continue;
                }
                ctx.check("upgrade preserves grade and name without consuming input", product.getCount() == 1
                    && NuclearGrade.read(product).orElse(0) == grade + 1 && input.getCount() == 3
                    && Component.literal("sample").equals(product.get(DataComponents.CUSTOM_NAME)), product.toString());
                ctx.check("empty output accepts product", mods.eln.nuclear.NuclearProcessing.acceptsOutput(ItemStack.EMPTY, product), "");
                var full = product.copyWithCount(product.getMaxStackSize());
                ctx.check("full output rejects product", !mods.eln.nuclear.NuclearProcessing.acceptsOutput(full, product), "");
                var altered = product.copy();
                altered.set(DataComponents.CUSTOM_NAME, Component.literal("different"));
                ctx.check("different output components cannot merge", !mods.eln.nuclear.NuclearProcessing.acceptsOutput(altered, product), "");
            }
            var absent = NuclearContent.CONCENTRATE.toStack();
            absent.remove(NuclearGrade.COMPONENT.get());
            ctx.check("missing grade cannot be upgraded", mods.eln.nuclear.NuclearProcessing.upgraded(absent).isEmpty(), "");
            var forged = new ItemStack(Items.CLAY_BALL);
            forged.set(NuclearGrade.COMPONENT.get(), 1);
            ctx.check("unrelated item cannot be upgraded", mods.eln.nuclear.NuclearProcessing.upgraded(forged).isEmpty(), "");
        }
    }


    private static final class CentrifugeWorkCase implements TestCase {
        public String id() { return "nuclear_centrifuge_work"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }
        public void measure(TestContext ctx) {
            var inventory = new net.minecraft.world.SimpleContainer(2);
            var work = new mods.eln.nuclear.CentrifugeWork();
            var input = NuclearContent.CONCENTRATE.toStack();
            input.set(DataComponents.CUSTOM_NAME, Component.literal("sample"));
            inventory.setItem(0, input.copyWithCount(2));
            double cost = mods.eln.nuclear.CentrifugeWork.COST_JOULES;
            work.tick(inventory, 0, 1, true, cost / 2, requested -> requested);
            ctx.check("partial paid work does not consume input", inventory.getItem(0).getCount() == 2 && work.paidJoules() == cost / 2, "");
            var saved = new net.minecraft.nbt.CompoundTag();
            work.write(saved);
            var restored = new mods.eln.nuclear.CentrifugeWork();
            restored.read(saved);
            restored.tick(inventory, 0, 1, false, cost, requested -> { throw new AssertionError("disabled machine requested energy"); });
            ctx.check("disabled work survives reload", restored.paidJoules() == cost / 2, "");
            restored.tick(inventory, 0, 1, true, cost, requested -> requested);
            var result = inventory.getItem(1);
            ctx.check("paid work consumes once and preserves metadata", inventory.getItem(0).getCount() == 1
                && result.getCount() == 1 && NuclearGrade.read(result).orElse(0) == 2
                && Component.literal("sample").equals(result.get(DataComponents.CUSTOM_NAME)), result.toString());
            restored.tick(inventory, 0, 1, true, cost / 2, requested -> requested);
            var swapped = inventory.getItem(0).copy();
            swapped.set(NuclearGrade.COMPONENT.get(), 2);
            inventory.setItem(0, swapped);
            restored.tick(inventory, 0, 1, true, cost, requested -> 0);
            ctx.check("swapping grade discards paid work", restored.paidJoules() == 0 && inventory.getItem(1).getCount() == 1, "");
            var blocked = new net.minecraft.world.SimpleContainer(2);
            blocked.setItem(0, NuclearContent.CONCENTRATE.toStack());
            var ready = new mods.eln.nuclear.CentrifugeWork();
            ready.tick(blocked, 0, 1, true, cost, requested -> {
                blocked.setItem(1, new ItemStack(Items.STONE));
                return requested;
            });
            var pending = new net.minecraft.nbt.CompoundTag();
            ready.write(pending);
            var afterLoad = new mods.eln.nuclear.CentrifugeWork();
            afterLoad.read(pending);
            blocked.setItem(1, ItemStack.EMPTY);
            afterLoad.tick(blocked, 0, 1, true, cost, requested -> { throw new AssertionError("work already paid"); });
            ctx.check("paid completion resumes after output obstruction and reload", blocked.getItem(0).isEmpty()
                && NuclearGrade.read(blocked.getItem(1)).orElse(0) == 2, blocked.getItem(1).toString());
        }
    }


    private static final class PoweredCentrifuge implements TestCase {
        private mods.eln.nuclear.CentrifugeElement machine;
        public String id() { return "nuclear_powered_centrifuge"; }
        public int width() { return 6; }
        public int ticks() { return 1100; }
        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            layout.feed(ctx.at(2, 1, 1), machine.front.left(), 8 + (32 << 6), mods.eln.Eln.MVU);
            machine.getInventory().setItem(0, NuclearContent.CONCENTRATE.toStack());
            machine.getInventory().setChanged();
        }
        public void measure(TestContext ctx) {
            var result = machine.getInventory().getItem(1);
            ctx.check("powered centrifuge consumes one concentrate and produces grade 2", machine.getInventory().getItem(0).isEmpty()
                && result.getCount() == 1 && NuclearGrade.read(result).orElse(0) == 2 && machine.machine.joulesTaken() >= mods.eln.nuclear.CentrifugeWork.COST_JOULES,
                "output=" + result + ", paid=" + machine.machine.joulesTaken());
        }
    }

}
