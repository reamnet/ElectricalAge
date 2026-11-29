package mods.eln.gametest.cases;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import mods.eln.gametest.Reload;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.RodFormerRecipe;
import mods.eln.nuclear.RodFormerWork;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT;
import static mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT;

public final class NuclearMaterialCases {
    private NuclearMaterialCases() {
    }

    public static void addTo(List<TestCase> cases) {
        cases.add(new ReferenceConcentrate());
        cases.add(new FuelAssemblyGrade());
        cases.add(new RodForming());
        cases.add(new RodRecipeContract());
        cases.add(new ProcessingBoundary());
        cases.add(new CentrifugeWorkCase());
        cases.add(new RodFormerWorkCase());
        cases.add(new RodFormerInterruption());
        cases.add(new RodFormerSavesConfig());
        cases.add(new PoweredCentrifuge());
        cases.add(new RodFormerAutomation());
        cases.add(new RecipeDecodeGrade());
        cases.add(new UnpoweredCentrifuge());
        cases.add(new DeviceBlockedOutput());
        cases.add(new CentrifugeMaxGrade());
        cases.add(new DeviceUpgradeGradeTwo());
        cases.add(new CentrifugeSidedRules());
        cases.add(new DeviceReloadMidWork());
        cases.add(new RegistryCompat());
        cases.add(new RecipeBookLive());
        cases.add(new JeiProcessingData());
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

            var syncProbes = new java.util.ArrayList<Boolean>();
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var rod = NuclearContent.FUEL_ROD.toStack();
                rod.set(NuclearGrade.COMPONENT.get(), grade);
                rod.setCount(7);
                rod.set(DataComponents.CUSTOM_NAME, Component.literal("qwen rod grade " + grade));
                var rodSync = stackSyncOk(level, rod);
                syncProbes.add(rodSync);
                ctx.check("grade " + grade + " fuel rod keeps count and custom name over network sync",
                    rodSync, rod.toString());
                var assembly = NuclearContent.FUEL_ASSEMBLY.toStack();
                assembly.set(NuclearGrade.COMPONENT.get(), grade);
                assembly.setCount(9);
                assembly.set(DataComponents.CUSTOM_NAME, Component.literal("qwen assembly grade " + grade));
                var assemblySync = stackSyncOk(level, assembly);
                syncProbes.add(assemblySync);
                ctx.check("grade " + grade + " fuel assembly keeps count and custom name over network sync",
                    assemblySync, assembly.toString());
            }
            ctx.check("qwen graded-stack-network",
                syncProbes.size() == 6 && syncProbes.stream().allMatch(Boolean::booleanValue), syncProbes.toString());

            original.remove(NuclearGrade.COMPONENT.get());
            var ungradedSave = ItemStack.CODEC.encodeStart(ops, original).getOrThrow();
            var ungradedReload = ItemStack.CODEC.parse(ops, ungradedSave).getOrThrow();
            ctx.check("an explicitly removed grade stays unusable after reload",
                NuclearGrade.read(ungradedReload).isEmpty() && !baseGradeInput.test(ungradedReload), "");
            var impostor = new ItemStack(Items.CLAY_BALL);
            impostor.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            ctx.check("an ordinary item cannot become nuclear fuel through components",
                NuclearGrade.read(impostor).isEmpty(), "");

            var gradeOk = true;
            var countOk = true;
            var nameOk = true;
            var problems = new StringBuilder();
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                int count = grade * 10;
                var name = Component.literal("graded sample " + grade);
                for (var item : List.of(NuclearContent.FUEL_ROD.get(), NuclearContent.FUEL_ASSEMBLY.get())) {
                    var stack = new ItemStack(item, count);
                    stack.set(NuclearGrade.COMPONENT.get(), grade);
                    stack.set(DataComponents.CUSTOM_NAME, name);
                    var savedGrade = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
                    var round = ItemStack.CODEC.parse(ops, savedGrade).getOrThrow();
                    if (!round.is(item) || NuclearGrade.read(round).orElse(0) != grade) {
                        gradeOk = false;
                        problems.append(item).append(" grade ").append(grade).append(" -> ").append(round).append(';');
                    }
                    if (round.getCount() != count) {
                        countOk = false;
                        problems.append(item).append(" count ").append(count).append(" -> ").append(round.getCount()).append(';');
                    }
                    if (!name.equals(round.get(DataComponents.CUSTOM_NAME))) {
                        nameOk = false;
                        problems.append(item).append(" name -> ").append(round.get(DataComponents.CUSTOM_NAME)).append(';');
                    }
                }
            }
            ctx.check("qwen graded-stack-persistence", gradeOk, problems.toString());
            ctx.check("stack count survives the NBT round trip at every grade", countOk, problems.toString());
            ctx.check("a custom name survives the NBT round trip at every grade", nameOk, problems.toString());
        }

        private static boolean stackSyncOk(net.minecraft.server.level.ServerLevel level, ItemStack original) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                ItemStack.STREAM_CODEC.encode(buffer, original);
                var synced = ItemStack.STREAM_CODEC.decode(buffer);
                return ItemStack.matches(original, synced)
                    && synced.getCount() == original.getCount()
                    && original.get(DataComponents.CUSTOM_NAME).equals(synced.get(DataComponents.CUSTOM_NAME))
                    && NuclearGrade.read(synced).orElse(-1) == NuclearGrade.read(original).orElse(-1);
            } finally {
                buffer.release();
            }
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

    private static final class RodRecipeContract implements TestCase {
        public String id() {
            return "nuclear_rod_recipe_contract";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var blank = NuclearContent.ROD_BLANK.toStack();
                blank.setCount(blank.getMaxStackSize());
                var concentrate = NuclearContent.CONCENTRATE.toStack();
                concentrate.set(NuclearGrade.COMPONENT.get(), grade);
                concentrate.setCount(concentrate.getMaxStackSize());
                var blankBefore = blank.copy();
                var concentrateBefore = concentrate.copy();
                var rod = RodFormerRecipe.assemble(blank, concentrate);
                ctx.check(grade == NuclearGrade.BASE
                        ? "qwen rod-recipe-contract"
                        : "full stacks of grade " + grade + " still form exactly one rod of the same grade",
                    rod.is(NuclearContent.FUEL_ROD.get()) && rod.getCount() == 1
                        && NuclearGrade.read(rod).orElse(0) == grade, rod.toString());
                ctx.check("grade " + grade + " full-stack inputs are left unchanged by forming",
                    unchanged(blank, blankBefore) && unchanged(concentrate, concentrateBefore),
                    blank.toString() + " + " + concentrate.toString());
                var tampered = RodFormerRecipe.assemble(blank, concentrate);
                tampered.setCount(tampered.getMaxStackSize());
                tampered.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
                var fresh = RodFormerRecipe.assemble(blank, concentrate);
                ctx.check("mutating one grade " + grade + " result leaves the next result fresh",
                    fresh.is(NuclearContent.FUEL_ROD.get()) && fresh.getCount() == 1
                        && NuclearGrade.read(fresh).orElse(0) == grade, fresh.toString());
            }

            var named = NuclearContent.CONCENTRATE.toStack();
            named.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            named.set(DataComponents.CUSTOM_NAME, Component.literal("Renamed contract concentrate"));
            var namedBlank = NuclearContent.ROD_BLANK.toStack();
            var namedRod = RodFormerRecipe.assemble(namedBlank, named);
            ctx.check("a custom-named concentrate still matches and yields a normal rod of the same grade",
                namedRod.is(NuclearContent.FUEL_ROD.get()) && namedRod.getCount() == 1
                    && NuclearGrade.read(namedRod).orElse(0) == NuclearGrade.BASE
                    && !namedRod.has(DataComponents.CUSTOM_NAME), namedRod.toString());

            var concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            var blank = NuclearContent.ROD_BLANK.toStack();
            ctx.check("swapping the inputs forms no rod",
                RodFormerRecipe.assemble(concentrate, blank).isEmpty(),
                concentrate.toString() + " + " + blank.toString());
            ctx.check("a wrong concentrate item forms no rod",
                RodFormerRecipe.assemble(blank, new ItemStack(Items.CLAY_BALL)).isEmpty(),
                blank.toString() + " + " + new ItemStack(Items.CLAY_BALL).toString());
            ctx.check("a wrong blank item forms no rod",
                RodFormerRecipe.assemble(new ItemStack(Items.IRON_NUGGET), concentrate).isEmpty(),
                new ItemStack(Items.IRON_NUGGET).toString() + " + " + concentrate.toString());
            ctx.check("a missing blank forms no rod",
                RodFormerRecipe.assemble(ItemStack.EMPTY, concentrate).isEmpty(), concentrate.toString());
            ctx.check("a missing concentrate forms no rod",
                RodFormerRecipe.assemble(blank, ItemStack.EMPTY).isEmpty(), blank.toString());

            var stripped = NuclearContent.CONCENTRATE.toStack();
            stripped.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            stripped.remove(NuclearGrade.COMPONENT.get());
            ctx.check("an explicitly removed grade forms no rod",
                RodFormerRecipe.assemble(blank, stripped).isEmpty(), stripped.toString());

            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var forged = new ItemStack(Items.CLAY_BALL);
                forged.set(NuclearGrade.COMPONENT.get(), grade);
                ctx.check("a forged grade " + grade + " component on an unrelated item forms no rod",
                    RodFormerRecipe.assemble(blank, forged).isEmpty(), forged.toString());
            }
        }

        private static boolean unchanged(ItemStack stack, ItemStack before) {
            return stack.getCount() == before.getCount()
                && ItemStack.isSameItemSameComponents(stack, before);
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
                var room = product.copyWithCount(product.getMaxStackSize() - 1);
                ctx.check("qwen upgrade-output-capacity", mods.eln.nuclear.NuclearProcessing.acceptsOutput(room, product), room.toString());
                var wrongGrade = product.copy();
                wrongGrade.set(NuclearGrade.COMPONENT.get(), grade);
                ctx.check("different grade output rejects product", !mods.eln.nuclear.NuclearProcessing.acceptsOutput(wrongGrade, product), wrongGrade.toString());
                var unrelated = new ItemStack(Items.STONE);
                ctx.check("unrelated item output rejects product", !mods.eln.nuclear.NuclearProcessing.acceptsOutput(unrelated, product), unrelated.toString());
                ctx.check("empty product is rejected by output", !mods.eln.nuclear.NuclearProcessing.acceptsOutput(room, ItemStack.EMPTY)
                    && !mods.eln.nuclear.NuclearProcessing.acceptsOutput(ItemStack.EMPTY, ItemStack.EMPTY), "");
                var untouched = input.copy();
                product.set(DataComponents.CUSTOM_NAME, Component.literal("relabelled product"));
                product.setCount(9);
                ctx.check(grade == NuclearGrade.BASE ? "qwen upgrade-input-purity"
                    : "mutating the grade " + grade + " product leaves the named input untouched",
                    input.getCount() == 3
                        && NuclearGrade.read(input).orElse(0) == grade
                        && Component.literal("sample").equals(input.get(DataComponents.CUSTOM_NAME))
                        && product.getCount() == 9
                        && NuclearGrade.read(product).orElse(0) == grade + 1
                        && Component.literal("relabelled product").equals(product.get(DataComponents.CUSTOM_NAME)),
                    "input=" + input + ", product=" + product);
                var isolated = mods.eln.nuclear.NuclearProcessing.upgraded(untouched);
                untouched.set(DataComponents.CUSTOM_NAME, Component.literal("relabelled input"));
                untouched.setCount(1);
                untouched.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
                ctx.check("mutating the grade " + grade + " input after upgrading leaves the product untouched",
                    isolated.getCount() == 1
                        && NuclearGrade.read(isolated).orElse(0) == grade + 1
                        && Component.literal("sample").equals(isolated.get(DataComponents.CUSTOM_NAME)),
                    "input=" + untouched + ", product=" + isolated);
            }
            var absent = NuclearContent.CONCENTRATE.toStack();
            absent.remove(NuclearGrade.COMPONENT.get());
            ctx.check("missing grade cannot be upgraded", mods.eln.nuclear.NuclearProcessing.upgraded(absent).isEmpty(), "");

            var stripped = NuclearContent.CONCENTRATE.toStack();
            stripped.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            stripped.remove(NuclearGrade.COMPONENT.get());
            var roundTripOps = ctx.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var removedSave = ItemStack.CODEC.encodeStart(roundTripOps, stripped).getOrThrow();
            var reloaded = ItemStack.CODEC.parse(roundTripOps, removedSave).getOrThrow();
            ctx.check("an explicitly removed grade survives a registry-aware codec save and reload",
                reloaded.is(NuclearContent.CONCENTRATE.get()) && NuclearGrade.read(reloaded).isEmpty(), removedSave.toString());
            ctx.check("qwen upgrade-removal-roundtrip",
                NuclearGrade.read(reloaded).isEmpty() && mods.eln.nuclear.NuclearProcessing.upgraded(reloaded).isEmpty(),
                removedSave.toString());
            var forged = new ItemStack(Items.CLAY_BALL);
            forged.set(NuclearGrade.COMPONENT.get(), 1);
            ctx.check("unrelated item cannot be upgraded", mods.eln.nuclear.NuclearProcessing.upgraded(forged).isEmpty(), "");
            for (var grade = NuclearGrade.BASE; grade < NuclearGrade.MAX; grade++) {
                var gradedRod = NuclearContent.FUEL_ROD.toStack();
                gradedRod.set(NuclearGrade.COMPONENT.get(), grade);
                ctx.check("a grade " + grade + " fuel rod is rejected as an upgrade input",
                    mods.eln.nuclear.NuclearProcessing.upgraded(gradedRod).isEmpty(), gradedRod.toString());
                var gradedAssembly = NuclearContent.FUEL_ASSEMBLY.toStack();
                gradedAssembly.set(NuclearGrade.COMPONENT.get(), grade);
                ctx.check("a grade " + grade + " fuel assembly is rejected as an upgrade input",
                    mods.eln.nuclear.NuclearProcessing.upgraded(gradedAssembly).isEmpty(), gradedAssembly.toString());
            }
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

            var noPower = new net.minecraft.world.SimpleContainer(2);
            var noPowerInput = NuclearContent.CONCENTRATE.toStack();
            noPowerInput.set(DataComponents.CUSTOM_NAME, Component.literal("no-power sample"));
            noPowerInput.setCount(2);
            noPower.setItem(0, noPowerInput);
            var expectedNoPowerInput = noPowerInput.copy();
            var starving = new mods.eln.nuclear.CentrifugeWork();
            for (int round = 0; round < 3; round++) {
                starving.tick(noPower, 0, 1, true, cost, requested -> 0);
            }
            ctx.check("qwen work-no-power", starving.paidJoules() == 0
                && ItemStack.matches(noPower.getItem(0), expectedNoPowerInput) && noPower.getItem(1).isEmpty(),
                "paid=" + starving.paidJoules() + ", input=" + noPower.getItem(0) + ", output=" + noPower.getItem(1));
            ctx.check("zero-delivered ticks never consume the input slot", noPower.getItem(0).getCount() == 2
                && starving.paidJoules() == 0, noPower.getItem(0).toString());
            ctx.check("zero-delivered ticks never create the output slot", noPower.getItem(1).isEmpty(), noPower.getItem(1).toString());
            var fullInventory = new net.minecraft.world.SimpleContainer(2);
            fullInventory.setItem(0, NuclearContent.CONCENTRATE.toStack());
            var fullWork = new mods.eln.nuclear.CentrifugeWork();
            fullWork.tick(fullInventory, 0, 1, true, cost / 2, requested -> requested);
            var fullProduct = NuclearContent.CONCENTRATE.toStack();
            fullProduct.set(NuclearGrade.COMPONENT.get(), 2);
            fullInventory.setItem(1, fullProduct.copyWithCount(fullInventory.getMaxStackSize(fullProduct)));
            var energyCalls = new int[1];
            fullWork.tick(fullInventory, 0, 1, true, cost, requested -> { energyCalls[0]++; return requested; });
            ctx.check("qwen work-output-full", energyCalls[0] == 0 && fullInventory.getItem(0).getCount() == 1
                && fullWork.paidJoules() == cost / 2,
                "energyCalls=" + energyCalls[0] + ", input=" + fullInventory.getItem(0) + ", paid=" + fullWork.paidJoules());
            var fullSaved = new net.minecraft.nbt.CompoundTag();
            fullWork.write(fullSaved);
            var fullReloaded = new mods.eln.nuclear.CentrifugeWork();
            fullReloaded.read(fullSaved);
            fullReloaded.tick(fullInventory, 0, 1, true, cost, requested -> { throw new AssertionError("full output must not request energy"); });
            ctx.check("full product stack stalls work without consuming input", fullInventory.getItem(0).getCount() == 1
                && fullInventory.getItem(1).getCount() == fullInventory.getMaxStackSize(fullProduct)
                && fullReloaded.paidJoules() == cost / 2, "output=" + fullInventory.getItem(1) + ", saved=" + fullSaved + ", paid=" + fullReloaded.paidJoules());
            var stalled = new net.minecraft.world.SimpleContainer(2);
            stalled.setItem(0, NuclearContent.CONCENTRATE.toStack().copyWithCount(1));
            stalled.setItem(1, new ItemStack(Items.IRON_INGOT));
            var stalledWork = new mods.eln.nuclear.CentrifugeWork();
            stalledWork.tick(stalled, 0, 1, true, cost, requested -> { throw new AssertionError("incompatible output must not request energy"); });
            ctx.check("qwen work-different-output", stalledWork.paidJoules() == 0
                && ItemStack.isSameItemSameComponents(stalled.getItem(0), NuclearContent.CONCENTRATE.toStack()) && stalled.getItem(0).getCount() == 1
                && ItemStack.isSameItemSameComponents(stalled.getItem(1), new ItemStack(Items.IRON_INGOT)) && stalled.getItem(1).getCount() == 1,
                "input=" + stalled.getItem(0) + ", output=" + stalled.getItem(1) + ", paid=" + stalledWork.paidJoules());
            // work-name-swap: paid work is bound to the input's full identity (item + components,
            // including the custom name). Swapping in a differently named concentrate of the same
            // grade discards the half-paid work, even when that tick delivers zero energy.
            var named = new net.minecraft.world.SimpleContainer(2);
            var first = NuclearContent.CONCENTRATE.toStack();
            first.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            first.set(DataComponents.CUSTOM_NAME, Component.literal("alpha feed"));
            named.setItem(0, first);
            var namedWork = new mods.eln.nuclear.CentrifugeWork();
            namedWork.tick(named, 0, 1, true, cost / 2, requested -> requested);
            ctx.check("half-paid work binds the named concentrate",
                namedWork.paidJoules() == cost / 2 && named.getItem(0).getCount() == 1 && named.getItem(1).isEmpty(),
                "paid=" + namedWork.paidJoules() + ", input=" + named.getItem(0) + ", output=" + named.getItem(1));
            var second = NuclearContent.CONCENTRATE.toStack();
            second.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            second.set(DataComponents.CUSTOM_NAME, Component.literal("beta feed"));
            named.setItem(0, second);
            namedWork.tick(named, 0, 1, true, 0, requested -> 0);
            ctx.check("qwen work-name-swap",
                namedWork.paidJoules() == 0 && named.getItem(1).isEmpty() && named.getItem(0).getCount() == 1,
                "paid=" + namedWork.paidJoules() + ", input=" + named.getItem(0) + ", output=" + named.getItem(1));

            // Reload against a changed input: paid work must not survive an input swap.
            var swapInv = new net.minecraft.world.SimpleContainer(2);
            var baseGrade = NuclearContent.CONCENTRATE.toStack();
            baseGrade.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            swapInv.setItem(0, baseGrade.copyWithCount(1));
            var preSwap = new mods.eln.nuclear.CentrifugeWork();
            preSwap.tick(swapInv, 0, 1, true, cost / 2, requested -> requested);
            var preSwapSaved = new net.minecraft.nbt.CompoundTag();
            preSwap.write(preSwapSaved);
            var preSwapLoaded = new mods.eln.nuclear.CentrifugeWork();
            preSwapLoaded.read(preSwapSaved);
            ctx.check("half paid work survives save and reload into a fresh instance", preSwapLoaded.paidJoules() == cost / 2, "");
            var nextGrade = baseGrade.copy();
            nextGrade.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE + 1);
            swapInv.setItem(0, nextGrade);
            ctx.check("swapped input is another valid upgradeable grade",
                NuclearGrade.read(swapInv.getItem(0)).orElse(0) == NuclearGrade.BASE + 1
                    && !mods.eln.nuclear.NuclearProcessing.upgraded(swapInv.getItem(0)).isEmpty(), swapInv.getItem(0).toString());
            preSwapLoaded.tick(swapInv, 0, 1, true, cost, requested -> 0);
            ctx.check("qwen work-reload-swap", preSwapLoaded.paidJoules() == 0 && swapInv.getItem(1).isEmpty(), "");
            // Invalid energy delivery reports must neither pay progress nor touch the inventory.
            double[] invalidReports = { -1.0, Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, cost + 1.0 };
            var invalidLabels = new String[] { "negative", "nan", "positive-infinity", "negative-infinity", "more-than-requested" };
            for (int i = 0; i < invalidReports.length; i++) {
                var fresh = new net.minecraft.world.SimpleContainer(2);
                fresh.setItem(0, NuclearContent.CONCENTRATE.toStack());
                var freshWork = new mods.eln.nuclear.CentrifugeWork();
                double delivery = invalidReports[i];
                freshWork.tick(fresh, 0, 1, true, cost, requested -> delivery);
                var label = i == 0 ? "qwen work-invalid-delivery"
                    : "invalid energy report (" + invalidLabels[i] + ") is rejected without progress";
                ctx.check(label, freshWork.paidJoules() == 0, freshWork.paidJoules() + "");
                ctx.check("invalid energy report (" + invalidLabels[i] + ") consumes no input and produces no output",
                    fresh.getItem(0).getCount() == 1 && NuclearGrade.read(fresh.getItem(0)).orElse(0) == NuclearGrade.BASE
                        && fresh.getItem(1).isEmpty(), fresh.getItem(0).toString());
            }
            // Corrupt saved work: the same partially valid operation, with invalid "paid" values in separate copies.
            var corruptInventory = new net.minecraft.world.SimpleContainer(2);
            corruptInventory.setItem(0, NuclearContent.CONCENTRATE.toStack());
            var corruptWork = new mods.eln.nuclear.CentrifugeWork();
            corruptWork.tick(corruptInventory, 0, 1, true, cost / 2, requested -> requested);
            var savedBase = new net.minecraft.nbt.CompoundTag();
            corruptWork.write(savedBase);
            var baseline = new mods.eln.nuclear.CentrifugeWork();
            baseline.read(savedBase.copy());
            ctx.check("partially paid operation serializes as a valid saved work",
                savedBase.contains("input") && savedBase.contains("paid") && baseline.paidJoules() == cost / 2, savedBase.toString());
            double[] corruptPaid = { -cost / 2, Double.NaN, Double.POSITIVE_INFINITY, cost + 1 };
            for (double value : corruptPaid) {
                var corruptTag = savedBase.copy();
                corruptTag.putDouble("paid", value);
                var fresh = new mods.eln.nuclear.CentrifugeWork();
                fresh.read(corruptTag);
                fresh.tick(corruptInventory, 0, 1, true, 0, requested -> { throw new AssertionError("corrupt work requested energy"); });
                ctx.check("qwen work-corrupt-saves", fresh.paidJoules() == 0
                    && corruptInventory.getItem(0).getCount() == 1 && corruptInventory.getItem(1).isEmpty(),
                    "paid=" + value);
            }
            var disabledInventory = new net.minecraft.world.SimpleContainer(2);
            disabledInventory.setItem(0, NuclearContent.CONCENTRATE.toStack());
            var stallWork = new mods.eln.nuclear.CentrifugeWork();
            stallWork.tick(disabledInventory, 0, 1, false, cost, requested -> { throw new AssertionError("disabled work requested energy"); });
            ctx.check("qwen work-disabled-stalls",
                stallWork.paidJoules() == 0 && disabledInventory.getItem(0).getCount() == 1 && disabledInventory.getItem(1).isEmpty(),
                stallWork.paidJoules() + "/" + disabledInventory.getItem(0) + "/" + disabledInventory.getItem(1));
            stallWork.tick(disabledInventory, 0, 1, true, cost / 2, requested -> requested);
            ctx.check("enabled work starts paying after a disabled stall",
                stallWork.paidJoules() == cost / 2 && disabledInventory.getItem(0).getCount() == 1 && disabledInventory.getItem(1).isEmpty(),
                stallWork.paidJoules() + "/" + disabledInventory.getItem(0).toString());
            var finalCap = new net.minecraft.world.SimpleContainer(2);
            finalCap.setItem(0, NuclearContent.CONCENTRATE.toStack());
            var capped = new mods.eln.nuclear.CentrifugeWork();
            capped.tick(finalCap, 0, 1, true, cost - 1, requested -> requested);
            ctx.check("all but one joule is paid before the final step", capped.paidJoules() == cost - 1
                && finalCap.getItem(0).getCount() == 1 && finalCap.getItem(1).isEmpty(), "paid=" + capped.paidJoules());
            var captured = new double[1];
            capped.tick(finalCap, 0, 1, true, cost * 16, req -> { captured[0] = req; return req; });
            ctx.check("qwen work-final-step", captured[0] == 1.0, "requested=" + captured[0]);
            ctx.check("final step produces exactly one product", finalCap.getItem(1).getCount() == 1
                && NuclearGrade.read(finalCap.getItem(1)).orElse(0) == 2, finalCap.getItem(1).toString());
            ctx.check("final step consumes exactly one input", finalCap.getItem(0).isEmpty(), finalCap.getItem(0).toString());
            var merge = new net.minecraft.world.SimpleContainer(2);
            var mergeInput = NuclearContent.CONCENTRATE.toStack();
            mergeInput.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            merge.setItem(0, mergeInput);
            var mergeProduct = NuclearContent.CONCENTRATE.toStack();
            mergeProduct.set(NuclearGrade.COMPONENT.get(), 2);
            merge.setItem(1, mergeProduct);
            var mergeWork = new mods.eln.nuclear.CentrifugeWork();
            mergeWork.tick(merge, 0, 1, true, cost, requested -> requested);
            ctx.check("qwen work-merge-product", merge.getItem(0).isEmpty()
                && merge.getItem(1).getCount() == 2 && NuclearGrade.read(merge.getItem(1)).orElse(0) == 2, merge.getItem(1).toString());
            mergeWork.tick(merge, 0, 1, true, cost, requested -> requested);
            ctx.check("repeated tick cannot create a third output", merge.getItem(0).isEmpty()
                && merge.getItem(1).getCount() == 2, merge.getItem(1).toString());
        }
    }


    /** Paid two-input rod forming: independent bindings, capped requests, commit-time recheck, single commit. */
    private static final class RodFormerWorkCase implements TestCase {
        public String id() { return "nuclear_rod_former_work"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }
        public void measure(TestContext ctx) {
            boolean rejected = false;
            try {
                new mods.eln.nuclear.RodFormerWork(Double.NaN);
            } catch (IllegalArgumentException e) {
                rejected = true;
            }
            ctx.check("a nonfinite work cost is rejected at construction", rejected, "");

            double cost = mods.eln.nuclear.RodFormerWork.COST_JOULES;
            var inventory = new net.minecraft.world.SimpleContainer(3);
            inventory.setItem(0, NuclearContent.ROD_BLANK.toStack().copyWithCount(3));
            var concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            inventory.setItem(1, concentrate.copyWithCount(2));
            var work = new mods.eln.nuclear.RodFormerWork();

            double[] lastRequest = {-1};
            work.tick(inventory, true, cost / 4, r -> { lastRequest[0] = r; return r; });
            ctx.check("partial paid work leaves both inputs and the output untouched",
                inventory.getItem(0).getCount() == 3 && inventory.getItem(1).getCount() == 2
                    && inventory.getItem(2).isEmpty() && work.paidJoules() == cost / 4, "");

            work.tick(inventory, true, cost, r -> { lastRequest[0] = r; return r + 1; });
            ctx.check("excess delivered energy is ignored", work.paidJoules() == cost / 4 && inventory.getItem(2).isEmpty(), "");

            var saved = new net.minecraft.nbt.CompoundTag();
            work.write(saved);
            var restored = new mods.eln.nuclear.RodFormerWork();
            restored.read(saved);
            ctx.check("a paid two-input operation survives save and reload", restored.paidJoules() == cost / 4, "");
            var otherCost = new mods.eln.nuclear.RodFormerWork(cost * 2);
            otherCost.read(saved);
            ctx.check("a different configured cost refuses the saved operation", otherCost.paidJoules() == 0, "");

            work.tick(inventory, true, cost, r -> { lastRequest[0] = r; return r; });
            var rod = inventory.getItem(2);
            ctx.check("qwen rod-former-work", lastRequest[0] == cost * 3 / 4
                && inventory.getItem(0).getCount() == 2 && inventory.getItem(1).getCount() == 1
                && rod.is(NuclearContent.FUEL_ROD.get()) && rod.getCount() == 1
                && NuclearGrade.read(rod).orElse(0) == NuclearGrade.MAX
                && work.paidJoules() == 0, rod.toString());
            ctx.check("the final request is capped at the unpaid remainder", lastRequest[0] == cost * 3 / 4, "");

            work.tick(inventory, true, cost / 2, r -> { lastRequest[0] = r; return r; });
            inventory.setItem(1, ItemStack.EMPTY);
            work.tick(inventory, true, cost, r -> { throw new AssertionError("a cancelled operation must not request energy"); });
            ctx.check("emptying one input cancels the paid work without a duplicate rod",
                work.paidJoules() == 0 && inventory.getItem(0).getCount() == 2
                    && inventory.getItem(1).isEmpty() && inventory.getItem(2).getCount() == 1,
                inventory.getItem(2).toString());
        }
    }


    private static final class RodFormerInterruption implements TestCase {
        public String id() { return "nuclear_rod_former_interruption"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }

        public void measure(TestContext ctx) {
            double cost = RodFormerWork.COST_JOULES;
            var inventory = rodInputs();
            var work = new RodFormerWork();
            work.tick(inventory, true, cost / 2, requested -> requested);
            work.tick(inventory, false, cost, RodFormerInterruption::unexpectedRequest);
            ctx.check("disabled rod forming retains paid work", work.paidJoules() == cost / 2
                && inventory.getItem(OUTPUT_SLOT).isEmpty(), "");

            for (int slot : new int[]{BLANK_SLOT, CONCENTRATE_SLOT}) {
                var held = rodInputs();
                var bound = new RodFormerWork();
                bound.tick(held, true, cost / 2, requested -> requested);
                var changed = held.getItem(slot).copy();
                if (slot == BLANK_SLOT) changed.set(DataComponents.CUSTOM_NAME, Component.literal("Replacement blank"));
                else changed.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
                held.setItem(slot, changed);
                bound.tick(held, true, 0, RodFormerInterruption::unexpectedRequest);
                ctx.check("changing components on rod input " + slot + " cancels work",
                    bound.paidJoules() == 0 && held.getItem(OUTPUT_SLOT).isEmpty(), "");
            }

            work.tick(inventory, true, cost, requested -> {
                inventory.setItem(OUTPUT_SLOT, new ItemStack(Items.STONE));
                return requested;
            });
            ctx.check("obstruction during final payment keeps both inputs and the finished payment",
                inventory.getItem(BLANK_SLOT).getCount() == 1 && inventory.getItem(CONCENTRATE_SLOT).getCount() == 1
                    && inventory.getItem(OUTPUT_SLOT).is(Items.STONE) && work.paidJoules() == cost, "");
            inventory.setItem(OUTPUT_SLOT, ItemStack.EMPTY);
            work.tick(inventory, true, 0, RodFormerInterruption::unexpectedRequest);
            work.tick(inventory, true, cost, RodFormerInterruption::unexpectedRequest);
            ctx.check("qwen rod-former-interruption", inventory.getItem(BLANK_SLOT).isEmpty()
                && inventory.getItem(CONCENTRATE_SLOT).isEmpty() && inventory.getItem(OUTPUT_SLOT).getCount() == 1
                && NuclearGrade.read(inventory.getItem(OUTPUT_SLOT)).orElse(0) == NuclearGrade.BASE && work.paidJoules() == 0, "");
        }

        private static double unexpectedRequest(double requested) {
            throw new AssertionError("Unexpected energy request: " + requested);
        }
    }

    private static final class RodFormerSavesConfig implements TestCase {
        public String id() { return "nuclear_rod_former_saves_config"; }
        public int ticks() { return 1; }
        public void build(TestContext ctx) { }

        public void measure(TestContext ctx) {
            double cost = 32;
            var inventory = rodInputs();
            inventory.getItem(BLANK_SLOT).set(DataComponents.CUSTOM_NAME, Component.literal("Named blank"));
            inventory.getItem(CONCENTRATE_SLOT).set(DataComponents.CUSTOM_NAME, Component.literal("Named concentrate"));
            var work = new RodFormerWork(cost);
            work.tick(inventory, true, 10, requested -> requested);
            var saved = new net.minecraft.nbt.CompoundTag();
            work.write(saved);
            ctx.check("paid work has named registry-backed inputs", saved.contains("blank")
                && saved.contains("concentrate") && saved.getDoubleOr("paid", 0) == 10, saved.toString());

            var changedCost = new RodFormerWork(cost + 1);
            assertRejected(ctx, inventory, changedCost, saved, "changed configured cost");

            var missing = saved.copy();
            missing.remove("blank");
            assertRejected(ctx, inventory, new RodFormerWork(cost), missing, "missing blank binding");
            var removedGrade = saved.copy();
            ItemStack stripped = inventory.getItem(CONCENTRATE_SLOT).copy();
            stripped.remove(NuclearGrade.COMPONENT.get());
            removedGrade.put("concentrate", java.util.Objects.requireNonNull(mods.eln.misc.Utils.saveItem(stripped)));
            assertRejected(ctx, inventory, new RodFormerWork(cost), removedGrade, "unset concentrate grade");
            var unknown = saved.copy();
            unknown.putInt("version", 2);
            assertRejected(ctx, inventory, new RodFormerWork(cost), unknown, "unknown version");
            for (double value : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY, cost + 1}) {
                var wrongPaid = saved.copy();
                wrongPaid.putDouble("paid", value);
                assertRejected(ctx, inventory, new RodFormerWork(cost), wrongPaid, "invalid paid value " + value);
            }
            for (double invalid : new double[]{0, -1, Double.NaN, Double.POSITIVE_INFINITY}) {
                boolean rejected = false;
                try {
                    new RodFormerWork(invalid);
                } catch (IllegalArgumentException expected) {
                    rejected = true;
                }
                ctx.check("invalid work cost " + invalid + " is rejected", rejected, "");
            }

            var restored = new RodFormerWork(cost);
            restored.read(saved.copy());
            ctx.check("named input binding and configured cost survive reload", restored.paidJoules() == 10, saved.toString());
            double[] lastRequest = {0};
            restored.tick(inventory, true, cost, requested -> {
                lastRequest[0] = requested;
                return requested;
            });
            ctx.check("qwen rod-former-saves-config", lastRequest[0] == 22 && restored.paidJoules() == 0
                && inventory.getItem(BLANK_SLOT).isEmpty() && inventory.getItem(CONCENTRATE_SLOT).isEmpty()
                && ItemStack.matches(inventory.getItem(OUTPUT_SLOT), NuclearContent.FUEL_ROD.toStack()), "");
            restored.write(saved);
            ctx.check("completed work clears the old save fields", saved.isEmpty(), saved.toString());
        }

        private static void assertRejected(TestContext ctx, net.minecraft.world.Container inventory, RodFormerWork work,
                                           net.minecraft.nbt.CompoundTag tag, String reason) {
            work.read(tag);
            work.tick(inventory, true, 0, RodFormerInterruption::unexpectedRequest);
            ctx.check("saved rod work rejects " + reason, work.paidJoules() == 0 && inventory.getItem(OUTPUT_SLOT).isEmpty()
                && inventory.getItem(BLANK_SLOT).getCount() == 1 && inventory.getItem(CONCENTRATE_SLOT).getCount() == 1, tag.toString());
        }
    }

    private static net.minecraft.world.SimpleContainer rodInputs() {
        var inventory = new net.minecraft.world.SimpleContainer(RodFormerRecipe.SLOT_COUNT);
        inventory.setItem(BLANK_SLOT, NuclearContent.ROD_BLANK.toStack());
        inventory.setItem(CONCENTRATE_SLOT, NuclearContent.CONCENTRATE.toStack());
        return inventory;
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


    /** Automation contract for the powered rod former inventory: both inputs on every face, output extract only. */
    private static final class RodFormerAutomation implements TestCase {
        public String id() {
            return "nuclear_rod_former_automation";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var inv = new mods.eln.nuclear.RodFormerInventory(null);
            var blank = NuclearContent.ROD_BLANK.toStack();
            var concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            var ungraded = NuclearContent.CONCENTRATE.toStack();
            ungraded.remove(NuclearGrade.COMPONENT.get());
            var rod = mods.eln.nuclear.RodFormerRecipe.assemble(blank, concentrate);
            var impostor = new ItemStack(Items.CLAY_BALL);
            impostor.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            var wrong = new ItemStack(Items.IRON_NUGGET);
            var expected = new int[]{mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT,
                mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT};

            var slotsOnce = true;
            for (var face : net.minecraft.core.Direction.values()) {
                slotsOnce &= java.util.Arrays.equals(inv.getSlotsForFace(face), expected);
            }
            ctx.check("every face exposes exactly the blank, concentrate and output slots once", slotsOnce,
                java.util.Arrays.toString(inv.getSlotsForFace(net.minecraft.core.Direction.DOWN)));

            var roles = true;
            for (int side = 0; side < 6; side++) {
                roles &= inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, blank, side)
                    && inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, concentrate, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, blank, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, concentrate, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT, blank, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT, concentrate, side)
                    && inv.isItemValidForSlot(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, blank)
                    && inv.isItemValidForSlot(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, concentrate)
                    && !inv.isItemValidForSlot(mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT, blank);
            }
            ctx.check("qwen rod-former-automation", roles,
                "blank=" + blank + ", concentrate=" + concentrate + ", rod=" + rod);

            var wrongRefused = true;
            for (int side = 0; side < 6; side++) {
                wrongRefused &= !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, impostor, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, impostor, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, wrong, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, wrong, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, rod, side)
                    && !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, rod, side);
            }
            ctx.check("wrong items and a formed rod are refused in both input roles on every face", wrongRefused,
                impostor.toString());

            var gradeRequired = true;
            for (int side = 0; side < 6; side++) {
                gradeRequired &= !inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, ungraded, side)
                    && inv.canInsertItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, blank, side);
            }
            ctx.check("an ungraded concentrate is refused in the concentrate role on every face", gradeRequired,
                ungraded.toString());

            var noInputExtract = true;
            var outputExtract = true;
            for (int side = 0; side < 6; side++) {
                noInputExtract &= !inv.canExtractItem(mods.eln.nuclear.RodFormerRecipe.BLANK_SLOT, blank, side)
                    && !inv.canExtractItem(mods.eln.nuclear.RodFormerRecipe.CONCENTRATE_SLOT, concentrate, side);
                outputExtract &= inv.canExtractItem(mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT, rod, side)
                    && !inv.canExtractItem(mods.eln.nuclear.RodFormerRecipe.OUTPUT_SLOT, new ItemStack(Items.STONE), side);
            }
            ctx.check("automation extracts only the formed rod and never either input", noInputExtract && outputExtract,
                rod.toString());
        }
    }
    /** Native recipe decoding keeps valid grades intact and refuses the grades the decoder is told it must reject. */
    private static final class RecipeDecodeGrade implements TestCase {
        public String id() {
            return "nuclear_recipe_decode_grade";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();
            var ops = level.registryAccess().createSerializationContext(JsonOps.INSTANCE);

            var shapeless = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": [
                    "eln:nuclear_rod_blank",
                    {
                      "neoforge:ingredient_type": "neoforge:components",
                      "items": "eln:nuclear_concentrate",
                      "components": {"eln:nuclear_grade": 2}
                    }
                  ],
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_rod",
                    "components": {"eln:nuclear_grade": 2}
                  }
                }
                """));
            var shaped = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shaped",
                  "category": "misc",
                  "pattern": ["C C"],
                  "key": {
                    "C": {
                      "neoforge:ingredient_type": "neoforge:components",
                      "items": "eln:nuclear_fuel_rod",
                      "components": {"eln:nuclear_grade": 3}
                    }
                  },
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_assembly",
                    "components": {"eln:nuclear_grade": 3}
                  }
                }
                """));
            var fractional = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": ["eln:nuclear_rod_blank"],
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_rod",
                    "components": {"eln:nuclear_grade": 2.5}
                  }
                }
                """));
            var outOfRange = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": ["eln:nuclear_rod_blank"],
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_rod",
                    "components": {"eln:nuclear_grade": 99}
                  }
                }
                """));
            var badIngredient = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": [
                    "eln:nuclear_rod_blank",
                    {
                      "neoforge:ingredient_type": "neoforge:components",
                      "items": "eln:nuclear_concentrate",
                      "components": {"eln:nuclear_grade": 5}
                    }
                  ],
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_rod",
                    "components": {"eln:nuclear_grade": 2}
                  }
                }
                """));
            var badFractionIngredient = Recipe.DIRECT_CODEC.parse(ops, JsonParser.parseString("""
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": [
                    "eln:nuclear_rod_blank",
                    {
                      "neoforge:ingredient_type": "neoforge:components",
                      "items": "eln:nuclear_concentrate",
                      "components": {"eln:nuclear_grade": 1.5}
                    }
                  ],
                  "result": {
                    "count": 1,
                    "id": "eln:nuclear_fuel_rod",
                    "components": {"eln:nuclear_grade": 2}
                  }
                }
                """));

            var shapelessRecipe = (ShapelessRecipe) shapeless.getOrThrow();
            var grade2Concentrate = NuclearContent.CONCENTRATE.toStack();
            grade2Concentrate.set(NuclearGrade.COMPONENT.get(), 2);
            var grade1Concentrate = NuclearContent.CONCENTRATE.toStack();
            grade1Concentrate.set(NuclearGrade.COMPONENT.get(), 1);
            var matchGrid = CraftingInput.of(2, 1, List.of(new ItemStack(NuclearContent.ROD_BLANK.get()), grade2Concentrate));
            var wrongGrid = CraftingInput.of(2, 1, List.of(new ItemStack(NuclearContent.ROD_BLANK.get()), grade1Concentrate));
            var shapelessResult = shapelessRecipe.assemble(matchGrid);
            ctx.check("valid graded shapeless sample decodes and crafts only its grade",
                shapelessRecipe.matches(matchGrid, level) && !shapelessRecipe.matches(wrongGrid, level)
                    && shapelessRecipe.result().item().is(Identifier.fromNamespaceAndPath("eln", "nuclear_fuel_rod"))
                    && shapelessResult.is(NuclearContent.FUEL_ROD.get())
                    && NuclearGrade.read(shapelessResult).orElse(0) == 2, shapelessResult.toString());

            var shapedRecipe = (ShapedRecipe) shaped.getOrThrow();
            var shapedGrid = CraftingInput.of(3, 1, List.of(rod(3), ItemStack.EMPTY, rod(3)));
            var shapedWrong = CraftingInput.of(3, 1, List.of(rod(2), ItemStack.EMPTY, rod(3)));
            var shapedResult = shapedRecipe.assemble(shapedGrid);
            ctx.check("valid graded shaped sample decodes and crafts only its grade",
                shapedRecipe.matches(shapedGrid, level) && !shapedRecipe.matches(shapedWrong, level)
                    && shapedResult.is(NuclearContent.FUEL_ASSEMBLY.get())
                    && NuclearGrade.read(shapedResult).orElse(0) == 3, shapedResult.toString());

            ctx.check("fractional grade result values are rejected", fractional.isError(), fractional.toString());
            ctx.check("qwen recipe-decoder-bad-grade", outOfRange.isError(), outOfRange.toString());
            ctx.check("component-aware inputs declaring invalid grades are rejected",
                badIngredient.isError() && badFractionIngredient.isError(),
                badIngredient + " / " + badFractionIngredient);
        }

        private static ItemStack rod(int grade) {
            var stack = NuclearContent.FUEL_ROD.toStack();
            stack.set(NuclearGrade.COMPONENT.get(), grade);
            return stack;
        }
    }
    private static final class UnpoweredCentrifuge implements TestCase {
        private mods.eln.nuclear.CentrifugeElement machine;

        public String id() {
            return "nuclear_device_unpowered";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 200;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            var input = NuclearContent.CONCENTRATE.toStack();
            input.set(NuclearGrade.COMPONENT.get(), 1);
            machine.getInventory().setItem(0, input);
            machine.getInventory().setChanged();
        }

        public void measure(TestContext ctx) {
            var input = machine.getInventory().getItem(0);
            var output = machine.getInventory().getItem(1);
            ctx.check("qwen device-unpowered", machine.machine.joulesTaken() == 0,
                "paid=" + machine.machine.joulesTaken());
            ctx.check("unpowered centrifuge leaves the grade-1 concentrate in the input slot",
                !input.isEmpty() && input.getCount() == 1 && NuclearGrade.read(input).orElse(0) == 1, input.toString());
            ctx.check("unpowered centrifuge produces no output without a source", output.isEmpty(), output.toString());
        }
    }

    private static final class DeviceBlockedOutput implements TestCase {
        private mods.eln.nuclear.CentrifugeElement machine;

        public String id() {
            return "nuclear_device_blocked";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 1100;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            layout.feed(ctx.at(2, 1, 1), machine.front.left(), 8 + (32 << 6), mods.eln.Eln.MVU);
            var obstructor = new ItemStack(Items.STONE);
            machine.getInventory().setItem(1, obstructor);
            var concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            machine.getInventory().setItem(0, concentrate);
            machine.getInventory().setChanged();
        }

        public void measure(TestContext ctx) {
            var input = machine.getInventory().getItem(0);
            var output = machine.getInventory().getItem(1);
            ctx.check("qwen device-blocked-output",
                input.getCount() == 1 && NuclearGrade.read(input).orElse(0) == NuclearGrade.BASE
                    && output.is(Items.STONE) && output.getCount() == 1
                    && machine.machine.joulesTaken() == 0,
                "input=" + input + ", output=" + output + ", paid=" + machine.machine.joulesTaken());
            ctx.check("blocked output leaves the grade 1 input concentrate untouched",
                input.is(NuclearContent.CONCENTRATE.get()) && input.getCount() == 1
                    && NuclearGrade.read(input).orElse(0) == NuclearGrade.BASE, input.toString());
            ctx.check("the obstructing item keeps its count in the output slot",
                output.is(Items.STONE) && output.getCount() == 1, output.toString());
            ctx.check("no machine work joules are taken while the output is blocked",
                machine.machine.joulesTaken() == 0, "paid=" + machine.machine.joulesTaken());
        }
    }


    /** A max-grade concentrate is invalid input: the powered centrifuge refuses it and books no work. */
    private static final class CentrifugeMaxGrade implements TestCase {
        private mods.eln.nuclear.CentrifugeElement machine;

        public String id() {
            return "nuclear_device_max_grade";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 1100;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            layout.feed(ctx.at(2, 1, 1), machine.front.left(), 8 + (32 << 6), mods.eln.Eln.MVU);
            var maxGrade = NuclearContent.CONCENTRATE.toStack();
            maxGrade.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            machine.getInventory().setItem(0, maxGrade);
            machine.getInventory().setChanged();
        }

        public void measure(TestContext ctx) {
            var input = machine.getInventory().getItem(0);
            var output = machine.getInventory().getItem(1);
            double paid = machine.machine.joulesTaken();
            ctx.check("qwen device-invalid-grade", input.getCount() == 1
                && NuclearGrade.read(input).orElse(0) == NuclearGrade.MAX
                && output.isEmpty() && paid == 0,
                "input=" + input + ", output=" + output + ", paid=" + paid);
            ctx.check("max-grade concentrate was not consumed", input.getCount() == 1
                && NuclearGrade.read(input).orElse(0) == NuclearGrade.MAX, input.toString());
            ctx.check("no product was made", output.isEmpty(), output.toString());
            ctx.check("machine work joules remain zero", paid == 0, String.valueOf(paid));
        }
    }

    /** Same centrifuge wiring as {@link PoweredCentrifuge}, but the charge is a grade-2 concentrate. */
    private static final class DeviceUpgradeGradeTwo implements TestCase {
        private mods.eln.nuclear.CentrifugeElement machine;
        public String id() { return "nuclear_device_grade_two"; }
        public int width() { return 6; }
        public int ticks() { return 1100; }
        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            layout.feed(ctx.at(2, 1, 1), machine.front.left(), 8 + (32 << 6), mods.eln.Eln.MVU);
            var input = NuclearContent.CONCENTRATE.toStack();
            input.set(NuclearGrade.COMPONENT.get(), 2);
            machine.getInventory().setItem(0, input);
            machine.getInventory().setChanged();
        }
        public void measure(TestContext ctx) {
            var result = machine.getInventory().getItem(1);
            ctx.check("qwen device-upgrade-grade-two", result.is(NuclearContent.CONCENTRATE.get())
                && result.getCount() == 1 && NuclearGrade.read(result).orElse(0) == 3,
                "output=" + result + ", input=" + machine.getInventory().getItem(0) + ", paid=" + machine.machine.joulesTaken());
            ctx.check("grade-2 input is fully consumed", machine.getInventory().getItem(0).isEmpty(),
                "input=" + machine.getInventory().getItem(0));
            ctx.check("centrifuge paid the full work cost", machine.machine.joulesTaken() >= mods.eln.nuclear.CentrifugeWork.COST_JOULES,
                "paid=" + machine.machine.joulesTaken());
        }
    }

    /**
     * Sided automation rules of a placed centrifuge, inspected face by face: grade 1 and grade 2
     * concentrate enter the input slot only; grade 3 and ordinary items are refused; only the output
     * slot can be extracted; no face exposes a way to insert into the output slot.
     */
    private static final class CentrifugeSidedRules implements TestCase {
        private mods.eln.nuclear.CentrifugeElement centrifuge;

        public String id() {
            return "nuclear_device_automation";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            centrifuge = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            var inventory = (mods.eln.compat.ISidedInventoryCompat) centrifuge.getInventory();
            var input = NuclearContent.CONCENTRATE.toStack();
            var product = NuclearContent.CONCENTRATE.toStack();
            product.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE + 1);
            inventory.setItem(0, input);
            inventory.setItem(1, product);
            inventory.setChanged();
        }

        public void measure(TestContext ctx) {
            var inventory = (mods.eln.compat.ISidedInventoryCompat) centrifuge.getInventory();
            var grade1 = NuclearContent.CONCENTRATE.toStack();
            var grade2 = NuclearContent.CONCENTRATE.toStack();
            grade2.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE + 1);
            var grade3 = NuclearContent.CONCENTRATE.toStack();
            grade3.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            var ordinary = new ItemStack(Items.STONE);

            boolean exposed = true;
            for (int side = 0; side < 6; side++) {
                boolean seesInput = false, seesOutput = false;
                for (int slot : inventory.getAccessibleSlotsFromSide(side)) {
                    if (slot == 0) seesInput = true;
                    if (slot == 1) seesOutput = true;
                }
                if (!seesInput || !seesOutput) exposed = false;
            }
            ctx.check("every face exposes the input and the output slot to automation", exposed, sides(inventory));

            boolean inputAccepts = true, outputRefuses = true;
            for (int side = 0; side < 6; side++) {
                if (!inventory.canInsertItem(0, grade1, side) || !inventory.canInsertItem(0, grade2, side)) inputAccepts = false;
                if (inventory.canInsertItem(1, grade1, side) || inventory.canInsertItem(1, grade2, side)) outputRefuses = false;
            }
            ctx.check("qwen device-automation", inputAccepts && outputRefuses,
                "insert mask slot0 g1=" + mask(inventory, 0, grade1) + " g2=" + mask(inventory, 0, grade2)
                    + " slot1 g1=" + mask(inventory, 1, grade1) + " g2=" + mask(inventory, 1, grade2));

            boolean refused = true;
            for (int side = 0; side < 6; side++) {
                if (inventory.canInsertItem(0, grade3, side) || inventory.canInsertItem(1, grade3, side)
                    || inventory.canInsertItem(0, ordinary, side) || inventory.canInsertItem(1, ordinary, side)) refused = false;
            }
            ctx.check("grade 3 concentrate and ordinary items are refused on every face", refused,
                "slot0 g3=" + mask(inventory, 0, grade3) + " ordinary=" + mask(inventory, 0, ordinary)
                    + " slot1 g3=" + mask(inventory, 1, grade3) + " ordinary=" + mask(inventory, 1, ordinary));

            var product = inventory.getItem(1);
            var input = inventory.getItem(0);
            boolean extractOutput = true, extractInput = false;
            for (int side = 0; side < 6; side++) {
                if (!inventory.canExtractItem(1, product, side)) extractOutput = false;
                if (inventory.canExtractItem(0, input, side)) extractInput = true;
            }
            ctx.check("only the output slot can be extracted from, on every face", extractOutput && !extractInput,
                "output slot=" + product + ", input slot=" + input);

            boolean noOutputInsertion = true;
            for (ItemStack probe : new ItemStack[]{grade1, grade2, grade3, ordinary}) {
                for (int side = 0; side < 6; side++) {
                    if (inventory.canInsertItem(1, probe, side)) noOutputInsertion = false;
                }
            }
            ctx.check("no face exposes a way to insert into the output slot", noOutputInsertion,
                "output insertion mask g1=" + mask(inventory, 1, grade1) + " g2=" + mask(inventory, 1, grade2)
                    + " g3=" + mask(inventory, 1, grade3) + " ordinary=" + mask(inventory, 1, ordinary));
        }

        /** The six faces' accessible slot lists, as "[0,1] ..." strings. */
        private static String sides(mods.eln.compat.ISidedInventoryCompat inventory) {
            var out = new StringBuilder();
            for (int side = 0; side < 6; side++) {
                out.append('[');
                int[] slots = inventory.getAccessibleSlotsFromSide(side);
                for (int i = 0; i < slots.length; i++) {
                    if (i > 0) out.append(',');
                    out.append(slots[i]);
                }
                out.append("] ");
            }
            return out.toString();
        }

        /** Which of the six faces allow the insertion, as a 6-character 0/1 string (index = side). */
        private static String mask(mods.eln.compat.ISidedInventoryCompat inventory, int slot, ItemStack probe) {
            var out = new StringBuilder();
            for (int side = 0; side < 6; side++) out.append(inventory.canInsertItem(slot, probe, side) ? '1' : '0');
            return out.toString();
        }
    }

    /**
     * The powered centrifuge saved and reloaded in the middle of its paid work: the paid joules and its
     * unconsumed grade 1 input survive the node reload, then the reloaded machine pays the remainder and
     * finishes with exactly one grade 2 product, consuming the single input exactly once.
     */
    private static final class DeviceReloadMidWork implements TestCase {
        private static final int RELOAD_TICK = 400;
        private mods.eln.nuclear.CentrifugeElement machine;
        private net.minecraft.core.BlockPos pos;
        private double progressBefore = -1, progressAfter = -1;
        private int inputBefore, inputAfter, outputBefore, outputAfter;

        public String id() {
            return "nuclear_device_reload";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 2400;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            pos = ctx.at(2, 1, 1);
            machine = (mods.eln.nuclear.CentrifugeElement) layout.device(8300, 2, 1);
            layout.feed(pos, machine.front.left(), 8 + (32 << 6), mods.eln.Eln.MVU);
            var concentrate = NuclearContent.CONCENTRATE.toStack();
            concentrate.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            concentrate.setCount(1);
            machine.getInventory().setItem(0, concentrate);
            machine.getInventory().setChanged();
            ctx.after(RELOAD_TICK, () -> {
                mods.eln.nuclear.CentrifugeWork before = TestContext.field(machine, "work");
                progressBefore = before.paidJoules();
                inputBefore = machine.getInventory().getItem(0).getCount();
                outputBefore = machine.getInventory().getItem(1).getCount();
                try {
                    Reload.node(ctx.level(), pos);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
                machine = (mods.eln.nuclear.CentrifugeElement) ((mods.eln.node.transparent.TransparentNode) ctx.nodeAt(pos)).element;
                mods.eln.nuclear.CentrifugeWork after = TestContext.field(machine, "work");
                progressAfter = after.paidJoules();
                inputAfter = machine.getInventory().getItem(0).getCount();
                outputAfter = machine.getInventory().getItem(1).getCount();
            });
        }

        public void measure(TestContext ctx) {
            double cost = mods.eln.nuclear.CentrifugeWork.COST_JOULES;
            var input = machine.getInventory().getItem(0);
            var output = machine.getInventory().getItem(1);
            ctx.check("qwen device-reload-midwork", progressBefore > 0 && progressBefore < cost && progressAfter == progressBefore,
                "before=" + progressBefore + " J, after=" + progressAfter + " J of " + cost);
            ctx.check("reload keeps the unfinished input untouched", inputBefore == 1 && inputAfter == 1 && outputBefore == 0 && outputAfter == 0,
                "in " + inputBefore + "->" + inputAfter + ", out " + outputBefore + "->" + outputAfter);
            ctx.check("reloaded work finishes from one input into exactly one grade 2 output", input.isEmpty()
                && output.getCount() == 1 && NuclearGrade.read(output).orElse(0) == 2,
                "input=" + input + ", output=" + output);
            ctx.check("the reloaded machine pays the remaining work", machine.machine.joulesTaken() >= cost - progressAfter - 400,
                "paid=" + machine.machine.joulesTaken() + " J, remaining=" + (cost - progressAfter) + " J");
        }
    }

    /**
     * Registry compatibility: the plain nuclear items and blocks keep their existing eln: registry IDs (both ores
     * as BlockItems of their blocks), the centrifuge stack and its placed descriptor stay transparent node 8300,
     * and the historical Nuclear Alarm stays six-node 6592 as a separate item.
     */
    private static final class RegistryCompat implements TestCase {
        private mods.eln.node.transparent.TransparentNodeElement centrifuge;

        public String id() {
            return "nuclear_registry_compat";
        }

        public int width() {
            return 6;
        }

        public int ticks() {
            return 5;
        }

        public void build(TestContext ctx) {
            var layout = new Wp10aCases.Layout(ctx, width());
            centrifuge = layout.device(8300, 2, 1);
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();

            String[] itemPaths = {"nuclear_ore", "deepslate_nuclear_ore", "nuclear_raw_ore", "nuclear_concentrate",
                "nuclear_rod_blank", "nuclear_fuel_rod", "nuclear_fuel_assembly"};
            var missing = new StringBuilder();
            for (String path : itemPaths) {
                if (!BuiltInRegistries.ITEM.containsKey(Identifier.fromNamespaceAndPath("eln", path))) {
                    missing.append("eln:").append(path).append(' ');
                }
            }
            boolean blocks = BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath("eln", "nuclear_ore"))
                && BuiltInRegistries.BLOCK.containsKey(Identifier.fromNamespaceAndPath("eln", "deepslate_nuclear_ore"));
            ctx.check("qwen nuclear-registry-compat", missing.length() == 0 && blocks,
                "missing items: " + missing + "blocks present: " + blocks);
            ctx.check("the nuclear items resolve by registry ID to their registered instances",
                BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_ore")) == NuclearContent.ORE_ITEM.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "deepslate_nuclear_ore")) == NuclearContent.DEEPSLATE_ORE_ITEM.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_raw_ore")) == NuclearContent.RAW_ORE.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_concentrate")) == NuclearContent.CONCENTRATE.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_rod_blank")) == NuclearContent.ROD_BLANK.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_fuel_rod")) == NuclearContent.FUEL_ROD.get()
                    && BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_fuel_assembly")) == NuclearContent.FUEL_ASSEMBLY.get(),
                "registry items differ from NuclearContent");
            var oreItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_ore"));
            var oreBlock = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_ore"));
            var deepItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "deepslate_nuclear_ore"));
            var deepBlock = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("eln", "deepslate_nuclear_ore"));
            ctx.check("both ore items are BlockItems of their registry blocks",
                oreItem instanceof BlockItem ore && ore.getBlock() == oreBlock && oreBlock == NuclearContent.ORE.get()
                    && deepItem instanceof BlockItem deep && deep.getBlock() == deepBlock && deepBlock == NuclearContent.DEEPSLATE_ORE.get(),
                "ore=" + oreItem + " deepslate=" + deepItem);

            var d8300 = mods.eln.Eln.transparentNodeItem.getDescriptor(8300);
            var centrifugeItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_centrifuge"));
            ctx.check("transparent node 8300 is the nuclear_centrifuge item",
                d8300 != null && d8300 instanceof mods.eln.nuclear.CentrifugeDescriptor
                    && "Nuclear Centrifuge".equals(d8300.name) && d8300.parentItemDamage == 8300
                    && d8300.parentItem == centrifugeItem
                    && "nuclear_centrifuge".equals(mods.eln.registry.ElnRegistry.nameOf("eln:transparent_node", 8300)),
                "descriptor=" + d8300);
            ctx.check("placed centrifuge descriptor resolves to 8300",
                centrifuge != null && centrifuge.transparentNodeDescriptor == d8300
                    && centrifuge.transparentNodeDescriptor.parentItemDamage == 8300,
                "placed=" + (centrifuge == null ? "null" : centrifuge.transparentNodeDescriptor));
            var stack = new ItemStack(centrifugeItem);
            var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var saved = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
            var restored = ItemStack.CODEC.parse(ops, saved).getOrThrow();
            ctx.check("registry-aware save keeps the centrifuge stack identity",
                restored.getItem() == centrifugeItem && mods.eln.Eln.transparentNodeItem.getDescriptor(restored) == d8300,
                saved.toString());
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess(), ConnectionType.NEOFORGE);
            try {
                ItemStack.STREAM_CODEC.encode(buffer, stack);
                var synced = ItemStack.STREAM_CODEC.decode(buffer);
                ctx.check("network sync keeps the centrifuge stack identity",
                    synced.getItem() == centrifugeItem && mods.eln.Eln.transparentNodeItem.getDescriptor(synced) == d8300,
                    synced.toString());
            } finally {
                buffer.release();
            }

            var alarm = mods.eln.Eln.sixNodeItem.getDescriptor(6592);
            var alarmItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("eln", "nuclear_alarm"));
            ctx.check("six node 6592 is the Nuclear Alarm",
                alarm != null && alarm instanceof mods.eln.sixnode.electricalalarm.ElectricalAlarmDescriptor
                    && "Nuclear Alarm".equals(alarm.name) && alarm.parentItemDamage == 6592
                    && alarm.parentItem == alarmItem
                    && "nuclear_alarm".equals(mods.eln.registry.ElnRegistry.nameOf("eln:six_node", 6592))
                    && mods.eln.Eln.itemsByName.get("Nuclear Alarm") == alarmItem,
                "descriptor=" + alarm);
            var nuclearItems = new net.minecraft.world.item.Item[]{
                NuclearContent.ORE_ITEM.get(), NuclearContent.DEEPSLATE_ORE_ITEM.get(), NuclearContent.RAW_ORE.get(),
                NuclearContent.CONCENTRATE.get(), NuclearContent.ROD_BLANK.get(), NuclearContent.FUEL_ROD.get(),
                NuclearContent.FUEL_ASSEMBLY.get()};
            var separate = true;
            for (var item : nuclearItems) {
                separate = separate && item != alarmItem;
            }
            var standard = mods.eln.Eln.sixNodeItem.getDescriptor(6593);
            ctx.check("the nuclear alarm is a different item",
                separate && alarmItem instanceof mods.eln.node.six.SixNodeItem && alarmItem != centrifugeItem
                    && standard != null && standard != alarm && standard.parentItem != alarmItem,
                "alarm=" + alarmItem);
        }
    }


    /**
     * The nuclear part of the JEI page data: fresh centrifuge grade-upgrade rows that match the live conversion and
     * cost, fresh stacks on every call, and the existing macerator route (station, one explicit raw-ore recipe, real
     * cost, base-grade output).
     */
    private static final class JeiProcessingData implements TestCase {
        public String id() {
            return "nuclear_jei_processing_data";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var orePageItems = mods.eln.compat.JeiPages.infos().stream()
                .filter(page -> page.key().equals("jei.eln.info.nuclear_ore"))
                .flatMap(page -> page.items().stream()).map(ItemStack::getItem)
                .collect(java.util.stream.Collectors.toSet());
            ctx.check("JEI explains acquisition of both nuclear ores and raw ore",
                orePageItems.equals(Set.of(NuclearContent.ORE_ITEM.get(), NuclearContent.DEEPSLATE_ORE_ITEM.get(),
                    NuclearContent.RAW_ORE.get()))
                    && net.minecraft.locale.Language.getInstance().has("jei.eln.info.nuclear_ore"),
                orePageItems.toString());
            double cost = mods.eln.nuclear.CentrifugeWork.COST_JOULES;
            var rows = mods.eln.compat.JeiPages.centrifugeUpgrades();
            ctx.check("qwen jei-processing-data",
                rows.size() == 2
                    && NuclearGrade.read(rows.get(0).in()).orElse(0) == NuclearGrade.BASE
                    && NuclearGrade.read(rows.get(0).out()).orElse(0) == NuclearGrade.BASE + 1
                    && NuclearGrade.read(rows.get(1).in()).orElse(0) == NuclearGrade.BASE + 1
                    && NuclearGrade.read(rows.get(1).out()).orElse(0) == NuclearGrade.MAX
                    && rows.get(0).joules() == cost
                    && rows.get(1).joules() == cost,
                rows.toString());
            for (int i = 0; i < 2; i++) {
                var row = rows.get(i);
                var live = mods.eln.nuclear.NuclearProcessing.upgraded(row.in());
                ctx.check("centrifuge row " + (i + 1) + " matches the live conversion and cost",
                    !live.isEmpty() && live.getCount() == 1
                        && ItemStack.isSameItemSameComponents(live, row.out())
                        && row.out().getCount() == 1
                        && row.joules() == cost
                        && NuclearGrade.read(live).orElse(0) == NuclearGrade.read(row.in()).orElse(0) + 1,
                    "live=" + live + ", listed=" + row.out());
            }

            // mutating the returned stacks must not affect a later call
            rows.get(0).in().set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            rows.get(0).in().setCount(64);
            rows.get(1).out().remove(NuclearGrade.COMPONENT.get());
            var again = mods.eln.compat.JeiPages.centrifugeUpgrades();
            ctx.check("mutating returned stacks does not affect a later call",
                NuclearGrade.read(again.get(0).in()).orElse(0) == NuclearGrade.BASE
                    && again.get(0).in().getCount() == 1
                    && NuclearGrade.read(again.get(1).out()).orElse(0) == NuclearGrade.MAX
                    && again.get(0).joules() == cost
                    // and the mutation was real: the first list kept it
                    && NuclearGrade.read(rows.get(0).in()).orElse(0) == NuclearGrade.MAX
                    && rows.get(0).in().getCount() == 64
                    && NuclearGrade.read(rows.get(1).out()).isEmpty(),
                again.toString());

            // the existing macerator route: a station, exactly one explicit raw-ore recipe, its actual cost and base-grade output
            var entry = mods.eln.compat.JeiPages.MACHINES.get("macerator");
            var list = entry == null ? null : entry.get();
            ctx.check("macerator route lists a station",
                list != null
                    && !list.getMachines().isEmpty()
                    && list.getRecipes().stream().allMatch(r -> !r.machineList.isEmpty()),
                list == null ? "no macerator entry" : "machines=" + list.getMachines());

            var raw = NuclearContent.RAW_ORE.toStack();
            var hits = list == null ? List.<mods.eln.misc.Recipe>of() : list.getRecipes().stream()
                .filter(r -> r.input.getItem() == NuclearContent.RAW_ORE.get())
                .toList();
            ctx.check("macerator route lists exactly one explicit raw-ore recipe",
                hits.size() == 1 && hits.get(0).input.getCount() == 1 && list != null && list.getRecipe(raw) == hits.get(0),
                "hits=" + hits);
            var out = hits.size() == 1 ? hits.get(0).output : new ItemStack[0];
            ctx.check("raw-ore recipe pays the actual cost",
                hits.size() == 1 && hits.get(0).energy > 0
                    // ElnMachineRecipes.recipeMacerator: base 4000 J, the raw ore is worth 2.0 x the base
                    && Math.abs(hits.get(0).energy - 2.0 * 4000.0) < 1e-9,
                hits.size() == 1 ? "energy=" + hits.get(0).energy : "no recipe");
            ctx.check("raw-ore recipe outputs exactly one base-grade concentrate",
                out.length == 1 && out[0].is(NuclearContent.CONCENTRATE.get())
                    && out[0].getCount() == 1
                    && NuclearGrade.read(out[0]).orElse(0) == NuclearGrade.BASE,
                out.length == 1 ? out[0].toString() : "no output");
        }
    }

    /**
     * Recipe book, live: the five shipped nuclear unlock advancements resolve through the server
     * advancement manager, each awards exactly its documented recipe set, every awarded ID resolves
     * through the RecipeManager, and the centrifuge reward is a shaped crafting recipe that assembles
     * its own loaded ingredients into the centrifuge item.
     */
    private static final class RecipeBookLive implements TestCase {
        public String id() {
            return "nuclear_recipe_book_live";
        }

        public int ticks() {
            return 1;
        }

        public void build(TestContext ctx) {
        }

        public void measure(TestContext ctx) {
            var level = ctx.level();
            var adv = level.getServer().getAdvancements();
            Map<String, Set<String>> expected = new java.util.LinkedHashMap<>();
            expected.put("nuclear_centrifuge", Set.of("eln:nuclear_centrifuge"));
            expected.put("nuclear_rod_former", Set.of("eln:nuclear_rod_former"));
            expected.put("nuclear_concentrate", Set.of("eln:nuclear_concentrate"));
            expected.put("nuclear_rod_blank", Set.of("eln:nuclear_rod_blank"));
            expected.put("nuclear_fuel_rod", Set.of("eln:nuclear_fuel_rod_grade_1",
                "eln:nuclear_fuel_rod_grade_2", "eln:nuclear_fuel_rod_grade_3"));
            expected.put("nuclear_fuel_assembly", Set.of("eln:nuclear_fuel_assembly_grade_1",
                "eln:nuclear_fuel_assembly_grade_2", "eln:nuclear_fuel_assembly_grade_3"));

            var missing = new java.util.ArrayList<String>();
            for (var name : expected.keySet())
                if (adv.get(Identifier.fromNamespaceAndPath("eln", "recipes/misc/" + name)) == null)
                    missing.add(name);
            ctx.check("recipe book: all nuclear unlock advancements load", missing.isEmpty(), missing.toString());

            var rm = level.getServer().getRecipeManager();
            var unresolved = new java.util.ArrayList<String>();
            for (var name : expected.keySet()) {
                var holder = adv.get(Identifier.fromNamespaceAndPath("eln", "recipes/misc/" + name));
                if (holder == null) continue;
                var awarded = new LinkedHashSet<String>();
                for (var key : holder.value().rewards().recipes())
                    awarded.add(key.identifier().toString());
                for (var id : awarded)
                    if (rm.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse(id))).isEmpty())
                        unresolved.add(id);
                ctx.check("recipe book: " + name + " awards exactly " + expected.get(name),
                    expected.get(name).equals(awarded), awarded.toString());
            }
            ctx.check("recipe book: every awarded recipe ID resolves through the RecipeManager",
                unresolved.isEmpty(), unresolved.toString());

            checkMachineRecipe(ctx, rm, "nuclear_centrifuge", "qwen recipe-book-live");
            checkMachineRecipe(ctx, rm, "nuclear_rod_former", "live rod former recipe yields one registered device");
        }

        private static void checkMachineRecipe(TestContext ctx, net.minecraft.world.item.crafting.RecipeManager rm,
                                               String path, String assertion) {
            var id = Identifier.fromNamespaceAndPath("eln", path);
            var recipe = rm.byKey(ResourceKey.create(Registries.RECIPE, id)).map(RecipeHolder::value)
                .filter(ShapedRecipe.class::isInstance).map(ShapedRecipe.class::cast).orElseThrow();
            var slots = new java.util.ArrayList<ItemStack>();
            for (var ing : recipe.getIngredients()) {
                slots.add(ing.flatMap(i -> i.items().findFirst()).map(h -> new ItemStack(h.value())).orElse(ItemStack.EMPTY));
            }
            var grid = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), slots);
            var result = recipe.assemble(grid);
            ctx.check(assertion, recipe.matches(grid, ctx.level())
                && result.is(BuiltInRegistries.ITEM.getValue(id)) && result.getCount() == 1, result.toString());
        }
    }
}
