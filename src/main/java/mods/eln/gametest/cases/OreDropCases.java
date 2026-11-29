package mods.eln.gametest.cases;

import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.registry.ElnRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** EA's lead and tungsten ores drop raw lead / raw tungsten as iron ore drops raw iron (Baughn 2026-10-19); silk touch
 *  keeps the ore; the raw pieces smelt and blast to ingots and macerate to dust. */
public final class OreDropCases {
    private OreDropCases() {
    }

    public static void addTo(List<TestCase> cases) {
        cases.add(new DropCase());
    }

    static final class DropCase implements TestCase {
        public String id() {
            return "ore_drops_raw";
        }

        public int width() {
            return 3;
        }

        public void build(TestContext c) {
        }

        public void measure(TestContext c) {
            var level = c.level();
            var silk = new ItemStack(Items.IRON_PICKAXE);
            silk.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH), 1);
            for (String m : new String[]{"lead", "tungsten"}) {
                Block ore = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("eln", m + "_ore"));
                var pos = c.at(1, 1, 1);
                level.setBlock(pos, ore.defaultBlockState(), 3);
                List<ItemStack> plain = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
                List<ItemStack> silky = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, silk);
                var raw = m.equals("lead") ? ElnRegistry.RAW_LEAD.get() : ElnRegistry.RAW_TUNGSTEN.get();
                c.check(m + " ore drops raw " + m, plain.size() == 1 && plain.get(0).is(raw), plain.toString());
                c.check(m + " ore with silk touch drops the ore", silky.size() == 1 && silky.get(0).is(ore.asItem()), silky.toString());
                var input = new net.minecraft.world.item.crafting.SingleRecipeInput(new ItemStack(raw));
                var sm = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMELTING, input, level);
                var bl = level.recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.BLASTING, input, level);
                String ingot = "eln:" + m + "_ingot";
                c.check("raw " + m + " smelts to an ingot", sm.isPresent() && BuiltInRegistries.ITEM.getKey(sm.get().value().assemble(input).getItem()).toString().equals(ingot),
                    sm.map(r -> r.value().assemble(input).toString()).orElse("none"));
                c.check("raw " + m + " blasts to an ingot", bl.isPresent(), bl.map(r -> r.value().assemble(input).toString()).orElse("none"));
                var mac = mods.eln.Eln.maceratorRecipes.getRecipe(new ItemStack(raw));
                c.check("raw " + m + " macerates to dust", mac != null, String.valueOf(mac));
            }
            boolean fortuneOnlyRaw = true, fortuneBounded = true, fortuneExceedsOne = true;
            for (Block ore : new Block[]{mods.eln.nuclear.NuclearContent.ORE.get(), mods.eln.nuclear.NuclearContent.DEEPSLATE_ORE.get()}) {
                var pos = c.at(1, 1, 1);
                level.setBlock(pos, ore.defaultBlockState(), 3);
                var plain = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, new ItemStack(Items.IRON_PICKAXE));
                var silky = Block.getDrops(ore.defaultBlockState(), level, pos, null, null, silk);
                c.check("nuclear ore drops raw ore", plain.size() == 1 && plain.get(0).is(mods.eln.nuclear.NuclearContent.RAW_ORE.get()), plain.toString());
                c.check("silk touch preserves nuclear ore", silky.size() == 1 && silky.get(0).is(ore.asItem()), silky.toString());
                c.check("nuclear ore requires an iron pickaxe", !new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(ore.defaultBlockState())
                    && new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(ore.defaultBlockState()), "");
                // fortune stays bounded (qwen ore-fortune-drops): the block's real loot table, a BLOCK context
                // (block state, origin, a fortune III iron pickaxe) and fixed nonzero seeds 1-64.
                var rawOre = mods.eln.nuclear.NuclearContent.RAW_ORE.get();
                var tableKey = ore.getLootTable().orElseThrow();
                var table = level.getServer().reloadableRegistries().getLootTable(tableKey);
                var lucky = new ItemStack(Items.IRON_PICKAXE);
                lucky.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE), 3);
                var params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.BLOCK_STATE, ore.defaultBlockState())
                    .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                    .withParameter(LootContextParams.TOOL, lucky)
                    .create(LootContextParamSets.BLOCK);
                int lo = Integer.MAX_VALUE, hi = 0;
                boolean onlyRaw = true, bounded = true, exceedsOne = false;
                for (long seed = 1; seed <= 64; seed++) {
                    List<ItemStack> rolls = table.getRandomItems(params, seed);
                    int total = 0;
                    for (ItemStack r : rolls) {
                        total += r.getCount();
                        if (!r.is(rawOre) || r.getCount() < 1 || r.getCount() > 4) { onlyRaw = false; bounded = false; }
                    }
                    if (total < 1 || total > 4) bounded = false;
                    lo = Math.min(lo, total);
                    hi = Math.max(hi, total);
                    if (total > 1) exceedsOne = true;
                }
                fortuneOnlyRaw &= onlyRaw; fortuneBounded &= bounded; fortuneExceedsOne &= exceedsOne;
                c.check(ore.asItem().toString() + " fortune: 64 seeded rolls give only raw nuclear ore", onlyRaw, ore.asItem().toString());
                c.check(ore.asItem().toString() + " fortune: counts stay within 1-4 on every seed", bounded, lo + ".." + hi);
                c.check(ore.asItem().toString() + " fortune: at least one seed yields more than one", exceedsOne, lo + ".." + hi);
            }
            c.check("qwen ore-fortune-drops", fortuneOnlyRaw && fortuneBounded && fortuneExceedsOne,
                "onlyRaw=" + fortuneOnlyRaw + " bounded=" + fortuneBounded + " exceedsOne=" + fortuneExceedsOne);
            var nuclearRecipe = mods.eln.Eln.maceratorRecipes.getRecipe(mods.eln.nuclear.NuclearContent.RAW_ORE.toStack());
            c.check("raw nuclear ore has a macerator recipe", nuclearRecipe != null, String.valueOf(nuclearRecipe));
            if (nuclearRecipe != null) {
                var rawOreItem = mods.eln.nuclear.NuclearContent.RAW_ORE.get();
                var concentrateItem = mods.eln.nuclear.NuclearContent.CONCENTRATE.get();
                boolean oneToOne = nuclearRecipe.input.is(rawOreItem) && nuclearRecipe.input.getCount() == 1
                    && nuclearRecipe.output.length == 1
                    && nuclearRecipe.output[0].is(concentrateItem)
                    && nuclearRecipe.output[0].getCount() == 1;
                int grade = oneToOne ? mods.eln.nuclear.NuclearGrade.read(nuclearRecipe.output[0]).orElse(-1) : -1;
                boolean gradeOne = oneToOne && grade == mods.eln.nuclear.NuclearGrade.BASE;
                boolean finitePositiveWork = nuclearRecipe.energy > 0.0 && Double.isFinite(nuclearRecipe.energy);
                boolean noRandomBonus = nuclearRecipe.extraWeights == null
                    && nuclearRecipe.getOutputCopy(new java.util.Random(2026)).length == 1
                    && nuclearRecipe.getOutputCopy(new java.util.Random(2026))[0].getCount() == 1;
                boolean rejectsUnrelated = nuclearRecipe.canBeCraftedBy(new ItemStack(rawOreItem, 1))
                    && !nuclearRecipe.canBeCraftedBy(new ItemStack(Items.IRON_INGOT))
                    && !nuclearRecipe.canBeCraftedBy(new ItemStack(concentrateItem))
                    && !nuclearRecipe.canBeCraftedBy(new ItemStack(ElnRegistry.RAW_LEAD.get()));
                c.check("qwen ore-macerator-output", gradeOne && finitePositiveWork && noRandomBonus && rejectsUnrelated,
                    "in=" + nuclearRecipe.input + " out=" + java.util.Arrays.toString(nuclearRecipe.output)
                        + " grade=" + grade + " energy=" + nuclearRecipe.energy
                        + " extra=" + (nuclearRecipe.extraWeights == null ? "none" : java.util.Arrays.toString(nuclearRecipe.extraWeights)));
                c.check("nuclear macerator: one raw ore in, one grade 1 concentrate out", oneToOne && gradeOne,
                    "in=" + nuclearRecipe.input + " out=" + java.util.Arrays.toString(nuclearRecipe.output) + " grade=" + grade);
                c.check("nuclear macerator work is finite and positive", finitePositiveWork, String.valueOf(nuclearRecipe.energy));
                c.check("nuclear macerator has no random bonus", noRandomBonus,
                    String.valueOf(nuclearRecipe.extraWeights == null ? "none" : java.util.Arrays.toString(nuclearRecipe.extraWeights)));
                c.check("nuclear macerator rejects unrelated inputs", rejectsUnrelated,
                    "iron=" + nuclearRecipe.canBeCraftedBy(new ItemStack(Items.IRON_INGOT))
                        + " concentrate=" + nuclearRecipe.canBeCraftedBy(new ItemStack(concentrateItem))
                        + " rawLead=" + nuclearRecipe.canBeCraftedBy(new ItemStack(ElnRegistry.RAW_LEAD.get())));
            }
            // qwen ore-macerator-stack: recipe count bounds + output copy independence for the actual nuclear raw ore recipe.
            int templateCount = nuclearRecipe.output[0].getCount();
            var one = nuclearRecipe.input.copy();
            one.setCount(1);
            var full = nuclearRecipe.input.copy();
            full.setCount(64);
            c.check("qwen ore-macerator-stack",
                mods.eln.Eln.maceratorRecipes.getRecipe(one) == nuclearRecipe && mods.eln.Eln.maceratorRecipes.getRecipe(full) == nuclearRecipe
                    && nuclearRecipe.canBeCraftedBy(one) && nuclearRecipe.canBeCraftedBy(full),
                "one=" + nuclearRecipe.canBeCraftedBy(one) + " full=" + nuclearRecipe.canBeCraftedBy(full) + " recipe=" + nuclearRecipe);
            c.check("raw nuclear ore macerator rejects an empty input",
                !nuclearRecipe.canBeCraftedBy(ItemStack.EMPTY) && mods.eln.Eln.maceratorRecipes.getRecipe(ItemStack.EMPTY) == null,
                "canBeCraftedBy(EMPTY)=" + nuclearRecipe.canBeCraftedBy(ItemStack.EMPTY) + " list=" + mods.eln.Eln.maceratorRecipes.getRecipe(ItemStack.EMPTY));
            var other = new ItemStack(Items.STONE);
            c.check("raw nuclear ore macerator rejects a different item",
                !nuclearRecipe.canBeCraftedBy(other), "canBeCraftedBy(stone)=" + nuclearRecipe.canBeCraftedBy(other));
            var firstCopy = nuclearRecipe.getOutputCopy();
            firstCopy[0].setCount(999);
            var secondCopy = nuclearRecipe.getOutputCopy();
            c.check("raw nuclear ore macerator output copy is independent of the registered template",
                nuclearRecipe.output[0].getCount() == templateCount
                    && secondCopy[0].getCount() == templateCount
                    && secondCopy[0].is(nuclearRecipe.output[0].getItem()),
                "template=" + nuclearRecipe.output[0].getCount() + " second=" + secondCopy[0].getCount());
            // tungsten needs an iron pickaxe (Baughn: it claimed a wooden one would do)
            var tung = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("eln", "tungsten_ore")).defaultBlockState();
            c.check("tungsten ore: a stone pickaxe can't mine it, an iron one can",
                !new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(tung) && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(tung)
                    && new ItemStack(Items.IRON_PICKAXE).isCorrectToolForDrops(tung), "");
        }
    }
}
