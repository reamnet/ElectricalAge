package mods.eln.gametest.cases;

import mods.eln.Eln;
import mods.eln.gametest.TestCase;
import mods.eln.transparentnode.industrial.IndustrialKind;
import mods.eln.transparentnode.industrial.WelderInventory;
import mods.eln.gametest.TestContext;
import mods.eln.generic.GenericItemBlockUsingDamageDescriptor;
import mods.eln.sixnode.electricalcable.UtilityCableDescriptor;
import mods.eln.sixnode.electricalcable.UtilityCables;
import mods.eln.transparentnode.kitchen.KitchenRecipe;
import mods.eln.transparentnode.kitchen.KitchenType;
import mods.eln.transparentnode.laundry.MatterMachineKind;
import mods.eln.transparentnode.laundry.WetEquipment;
import mods.eln.utility.CutoutFuse;
import mods.eln.utility.DistributionKind;
import mods.eln.utility.PoleHardware;
import mods.eln.misc.RecipesList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * Survival acquisition for JEI-listed items. The audit grows the set obtainable from vanilla through recipe displays,
 * machine recipe lists, plugin pages and native processing or recovery. Each missing item is named in the log.
 */
public final class JeiAuditCases {
    private JeiAuditCases() {
    }

    /** One way to make something, as JEI shows it: each slot takes any of its items; the station is needed too. */
    record Way(String source, List<Set<Item>> slots, Set<Item> out) {
    }

    record RetiredItem(String path, int descriptorId, mods.eln.node.DescriptorRegistry<?> registry) {}

    public static void addTo(List<TestCase> cases) {
        cases.add(new TestCase() {
            public String id() { return "gameplay_v4_retired_items_preserve_identity_without_recipe_or_listing"; }
            public int ticks() { return 1; }
            public void build(TestContext ctx) {}

            public void measure(TestContext ctx) {
                var retired = List.of(
                    new RetiredItem("experimental_wall_outlet", 7968, Eln.transparentNodeItem),
                    new RetiredItem("deep_baffle_recessed_light", 4140, Eln.sixNodeItem),
                    new RetiredItem("suspended_factory_fluorescent_light", 4125, Eln.sixNodeItem),
                    new RetiredItem("surface_linear_led_strip", 4357, Eln.sixNodeItem),
                    new RetiredItem("armored_oval_bulkhead_light", 4365, Eln.sixNodeItem),
                    new RetiredItem("mini_deep_baffle_dot_light", 4385, Eln.sixNodeItem),
                    new RetiredItem("mini_eyeball_dot_spotlight", 4384, Eln.sixNodeItem),
                    new RetiredItem("industrial_yard_area_light", 4368, Eln.sixNodeItem),
                    new RetiredItem("offset_twin_arm_parking_lot_light", 4395, Eln.sixNodeItem),
                    new RetiredItem("multicolor_party_wash_light", 4403, Eln.sixNodeItem),
                    new RetiredItem("69_kv_to_12_5_kv_substation_transformer", 8016, Eln.transparentNodeItem),
                    new RetiredItem("230_kv_to_69_kv_substation_transformer", 8017, Eln.transparentNodeItem),
                    new RetiredItem("69_kv_three_phase_substation_disconnect", 8018, Eln.transparentNodeItem),
                    new RetiredItem("230_kv_three_phase_substation_disconnect", 8019, Eln.transparentNodeItem),
                    new RetiredItem("variable_frequency_motor_drive", 8069, Eln.transparentNodeItem),
                    new RetiredItem("12_5kv_single_phase_fused_underground_feeder", 8033, Eln.transparentNodeItem),
                    new RetiredItem("fused_underground_120_240v_service_pedestal", 8032, Eln.transparentNodeItem),
                    new RetiredItem("underground_service_entrance_riser", 8129, Eln.transparentNodeItem),
                    new RetiredItem("120_240v_underground_service_handhole", 8130, Eln.transparentNodeItem),
                    new RetiredItem("240v_incandescent_light_bulb", 306, Eln.sharedItem),
                    new RetiredItem("240v_fluorescent_light_bulb", 312, Eln.sharedItem),
                    new RetiredItem("240v_led_light_bulb", 303, Eln.sharedItem)
                );
                var ways = ways(ctx);
                var hidden = mods.eln.compat.JeiPages.hidden();
                net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(ctx.level().enabledFeatures(), true, ctx.level().registryAccess());
                var listed = net.minecraft.world.item.CreativeModeTabs.searchTab().getDisplayItems();
                for (var entry : retired) {
                    var registered = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("eln", entry.path()));
                    var descriptor = entry.registry().getDescriptor(entry.descriptorId());
                    ctx.check(entry.path() + " keeps its original nonempty item and descriptor",
                        descriptor != null && entry.registry().getDescriptor(new ItemStack(registered)) == descriptor, entry.path());
                    ctx.check(entry.path() + " is absent from both creative search and JEI",
                        listed.stream().noneMatch(stack -> stack.is(registered)) && hidden.contains(registered), entry.path());
                    var references = ways.stream().filter(way -> way.out().contains(registered) ||
                        way.slots().stream().anyMatch(slot -> slot.contains(registered))).map(Way::source).toList();
                    ctx.check(entry.path() + " has no recipe output or dependency", references.isEmpty(), references.toString());
                }
            }
        });

        cases.add(new TestCase() {
            public String id() { return "forkpatch_dust_and_ntc_acquisition"; }
            public void build(TestContext ctx) {}

            public void measure(TestContext ctx) {
                checkDust(ctx, Items.DYE.blue(), "Lapis Dust");
                checkDust(ctx, Items.DIAMOND, "Diamond Dust");

                ItemStack copper = Eln.findItemStack("Copper Cable", 1);
                var grid = CraftingInput.of(3, 1, List.of(copper, Eln.findItemStack("Silicon Dust", 1), copper.copy()));
                ItemStack output = ctx.level().recipeAccess().getRecipeFor(RecipeType.CRAFTING, grid, ctx.level())
                    .map(holder -> holder.value().assemble(grid)).orElse(ItemStack.EMPTY);
                ctx.check("source copper-silicon-copper recipe makes one NTC thermistor",
                    output.is(Eln.findItemStack("NTC Thermistor", 1).getItem()) && output.getCount() == 1, output.toString());
            }
        });

        cases.add(new TestCase() {
            public String id() {
                return "jei_every_item_reachable";
            }

            public int ticks() {
                return 1;
            }

            public void build(TestContext ctx) {
            }

            public void measure(TestContext ctx) {
                List<Way> ways = ways(ctx);
                Set<Item> hidden = mods.eln.compat.JeiPages.hidden();
                // The fork retains two legacy heat turbines. Upstream also hides the legacy large alloy pipe kit.
                int expectHidden = 40 + (net.neoforged.fml.ModList.get().isLoaded("stasisdelvers") ? 0 : 1);
                ctx.check("the hidden items are all found", hidden.size() == expectHidden, hidden.size() + " items");
                ctx.check("the 1 kV descriptor is hidden while its kit is available",
                    hidden.stream().anyMatch(item -> itemName(item).equals("1kv_cable")), "missing eln:1kv_cable");
                // the oil route's pages (Baughn 2026-11-09: JEI had none): four machines, making raw rubber, sulfur and carbon black
                Set<String> made = new java.util.TreeSet<>();
                for (var st : mods.eln.compat.JeiPages.oilSteps()) for (var o : st.out()) for (ItemStack x : o.items()) made.add(itemName(x.getItem()));
                ctx.check("the oil route has its JEI pages", mods.eln.compat.JeiPages.oilSteps().size() == 4
                    && made.containsAll(List.of("raw_rubber", "sulfur_dust", "carbon_black")), mods.eln.compat.JeiPages.oilSteps().size() + " steps, " + made);
                Set<Item> have = new LinkedHashSet<>();
                for (Item i : BuiltInRegistries.ITEM) if (!isEln(i)) have.add(i);
                net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(ctx.level().enabledFeatures(), true, ctx.level().registryAccess());
                Set<Item> listed = new LinkedHashSet<>();
                for (ItemStack st : net.minecraft.world.item.CreativeModeTabs.searchTab().getDisplayItems()) listed.add(st.getItem());
                boolean grew = true;
                while (grew) {
                    grew = false;
                    for (Way w : ways) {
                        if (have.containsAll(w.out())) continue;
                        boolean ok = true;
                        for (Set<Item> s : w.slots()) if (s.stream().noneMatch(have::contains)) { ok = false; break; }
                        if (ok) grew |= have.addAll(w.out());
                    }
                }
                TreeMap<String, String> missing = new TreeMap<>();
                for (Item i : BuiltInRegistries.ITEM) {
                    // JEI lists what the creative tabs list; spawn eggs come from creative, as vanilla's
                    if (!isEln(i) || have.contains(i) || hidden.contains(i) || !listed.contains(i) || i instanceof net.minecraft.world.item.SpawnEggItem) continue;
                    List<String> how = new ArrayList<>();
                    for (Way w : ways) if (w.out().contains(i)) {
                        List<String> lack = new ArrayList<>();
                        for (Set<Item> s : w.slots()) if (s.stream().noneMatch(have::contains))
                            lack.add(s.isEmpty() ? "(empty slot)" : itemName(s.iterator().next()) + (s.size() > 1 ? "|+" + (s.size() - 1) : ""));
                        how.add(w.source() + " needs " + lack);
                    }
                    missing.put(itemName(i), how.isEmpty() ? "no page" : String.join("; ", how));
                }
                for (var e : missing.entrySet()) ctx.line("INFO jei: " + e.getKey() + ": " + e.getValue());
                ctx.check("every EA item in JEI has a way to make it from vanilla", missing.isEmpty(),
                    missing.size() + " unreachable of " + listed.stream().filter(JeiAuditCases::isEln).count() + " listed, " + ways.size() + " ways");
            }
        });
    }

    private static void checkDust(TestContext ctx, Item input, String output) {
        var recipe = Eln.maceratorRecipes.getRecipe(new ItemStack(input));
        ctx.check("source macerator recipe produces one " + output + " for 8 kJ",
            recipe != null && recipe.energy == 8000 && recipe.output.length == 1
                && recipe.output[0].is(Eln.findItemStack(output, 1).getItem()) && recipe.output[0].getCount() == 1,
            input.toString());
    }

    static boolean isEln(Item i) {
        return BuiltInRegistries.ITEM.getKey(i).getNamespace().equals("eln");
    }

    static String itemName(Item i) {
        return BuiltInRegistries.ITEM.getKey(i).getPath();
    }

    static Set<Item> items(SlotDisplay d, net.minecraft.util.context.ContextMap c) {
        Set<Item> s = new LinkedHashSet<>();
        for (ItemStack st : d.resolveForStacks(c)) if (!st.isEmpty()) s.add(st.getItem());
        return s;
    }

    static Set<Item> one(ItemStack s) {
        Set<Item> r = new LinkedHashSet<>();
        if (s != null && !s.isEmpty()) r.add(s.getItem());
        return r;
    }

    static List<Way> ways(TestContext ctx) {
        List<Way> ways = new ArrayList<>();
        var c = SlotDisplayContext.fromLevel(ctx.level());
        for (RecipeHolder<?> h : ctx.level().recipeAccess().getRecipes()) {
            if (h.value().isSpecial()) continue;
            for (RecipeDisplay d : h.value().display()) {
                List<Set<Item>> slots = new ArrayList<>();
                if (d instanceof ShapedCraftingRecipeDisplay s) s.ingredients().forEach(x -> { var i = items(x, c); if (!i.isEmpty()) slots.add(i); });
                else if (d instanceof ShapelessCraftingRecipeDisplay s) s.ingredients().forEach(x -> slots.add(items(x, c)));
                else if (d instanceof FurnaceRecipeDisplay f) slots.add(items(f.ingredient(), c));
                else continue;   // (smithing, stonecutting: none of EA's)
                ways.add(new Way(h.id().identifier().getPath(), slots, items(d.result(), c)));
            }
        }
        // the cable- and pipe-kit examples the plugin adds to crafting
        for (var h : mods.eln.node.voxel.CableKitRecipes.examples()) addCrafting(ways, "cable kit example", h.value(), c);
        for (var h : mods.eln.node.voxel.PipeKitRecipes.examples()) addCrafting(ways, "pipe kit example", h.value(), c);
        for (var step : mods.eln.transparentnode.wiremachine.WireProductionRecipes.steps()) {
            List<Set<Item>> slots = new ArrayList<>();
            slots.add(one(step.getMachine()));
            for (ItemStack input : step.getInputs()) slots.add(one(input));
            for (ItemStack catalyst : step.getCatalysts()) slots.add(one(catalyst));
            ways.add(new Way("ForkPatch wire " + step.getKind(), slots, one(step.getOutput())));
        }
        for (var example : mods.eln.transparentnode.fabricator.FabricationRecipes.examples()) {
            List<Set<Item>> slots = new ArrayList<>();
            slots.add(one(mods.eln.Eln.findItemStack("Fabricator", 1)));
            for (ItemStack input : example.getInputs()) slots.add(one(input));
            ways.add(new Way("chip fabrication", slots, one(example.getOutput())));
        }
        Set<Item> frameMaterial = one(new ItemStack(WelderInventory.frameMaterial()));
        ways.add(new Way("electric welding station", List.of(one(Eln.findItemStack(IndustrialKind.WELDER.getTitle(), 1)),
            frameMaterial, frameMaterial), one(WelderInventory.frameOutput())));
        addNativeAcquisition(ways, ctx.level());
        // the machines' lists, needing a machine that makes them
        for (var e : mods.eln.compat.JeiPages.MACHINES.entrySet()) {
            RecipesList list = e.getValue().get();
            Set<Item> machines = new LinkedHashSet<>();
            for (ItemStack m : list.getMachines()) machines.addAll(one(m));
            for (mods.eln.misc.Recipe r : list.getRecipes()) {
                Set<Item> out = new LinkedHashSet<>();
                for (ItemStack o : r.output) out.addAll(one(o));
                ways.add(new Way(e.getKey(), List.of(one(r.input), machines), out));
            }
        }
        // the plugin's own pages: resin, annealing, wire drawing, information
        for (var r : mods.eln.compat.JeiPages.resins()) ways.add(new Way("resin collector", List.of(one(r.collector())), one(r.resin())));
        for (var a : mods.eln.compat.JeiPages.anneals()) ways.add(new Way("anneal", List.of(one(a.in()), one(mods.eln.compat.JeiPages.furnace())), one(a.out())));
        Set<Item> drawers = new LinkedHashSet<>();
        for (ItemStack m : mods.eln.compat.JeiPages.drawers()) drawers.addAll(one(m));
        for (var d : mods.eln.compat.JeiPages.draws())
        {
            List<Set<Item>> slots = new ArrayList<>(List.of(one(d.copper())));
            if (!d.rubber().isEmpty()) slots.add(one(d.rubber()));
            if (!d.extra().isEmpty()) slots.add(one(d.extra()));
            slots.add(drawers);
            ways.add(new Way("wire drawing", slots, one(d.out())));
        }
        // pipe bending (Baughn 2026-12-06): the 48 V machine's examples by either machine, the rest by the 230 V one
        List<ItemStack> benders = mods.eln.compat.JeiPages.benders();
        for (var b : mods.eln.compat.JeiPages.bends()) {
            Set<Item> by = new LinkedHashSet<>();
            for (int k = b.small() ? 0 : benders.size() - 1; k < benders.size(); k++) by.addAll(one(benders.get(k)));
            ways.add(new Way("pipe bending", List.of(one(b.plates()), by), one(b.out())));
        }
        // Item outputs from processing inputs and a station. Oil fluids arrive by pipe.
        var processing = new ArrayList<>(mods.eln.compat.JeiPages.oilSteps());
        processing.addAll(mods.eln.compat.JeiPages.nuclearSteps());
        for (var st : processing) {
            List<Set<Item>> slots = new ArrayList<>(List.of(one(st.machine())));
            for (var in : st.in()) if (!in.items().isEmpty()) {
                Set<Item> alt = new LinkedHashSet<>();
                for (ItemStack x : in.items()) alt.addAll(one(x));
                slots.add(alt);
            }
            Set<Item> out = new LinkedHashSet<>();
            for (var o : st.out()) for (ItemStack x : o.items()) out.addAll(one(x));
            ways.add(new Way(st.key(), slots, out));
        }
        for (var i : mods.eln.compat.JeiPages.infos()) {
            Set<Item> out = new LinkedHashSet<>();
            for (ItemStack st : i.items()) out.addAll(one(st));
            ways.add(new Way(i.key(), List.of(), out));
        }
        return ways;
    }

    private static void addNativeAcquisition(List<Way> ways, ServerLevel level) {
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        addKitchen(ways, level, KitchenType.TOASTER, new ItemStack(Items.BREAD), ItemStack.EMPTY);
        addKitchen(ways, level, KitchenType.COFFEE, new ItemStack(Items.COCOA_BEANS), water);
        addKitchen(ways, level, KitchenType.KETTLE, water, ItemStack.EMPTY);
        for (Item fruit : List.of(Items.APPLE, Items.MELON_SLICE, Items.SWEET_BERRIES))
            addKitchen(ways, level, KitchenType.BLENDER, new ItemStack(fruit), water);
        addKitchen(ways, level, KitchenType.RICE, new ItemStack(Items.WHEAT), water);

        // One bucket represents the litre delivered to the washer's fluid input. The tool must first be damaged in use.
        var tool = new ItemStack(Items.IRON_PICKAXE);
        tool.setDamageValue(1);
        if (WetEquipment.INSTANCE.washable(tool))
            ways.add(new Way("powered wash (damaged tool and 1 L of piped water)",
                List.of(one(Eln.findItemStack(MatterMachineKind.WASHER.getTitle(), 1)), one(tool), Set.of(Items.WATER_BUCKET)),
                one(WetEquipment.INSTANCE.wash(tool))));

        var cartridge = Eln.findItemStack(PoleHardware.INSTANCE.getFuseNames().get(0), 1);
        var cutout = new CutoutFuse();
        cutout.removeCartridge();
        if (cutout.insertCartridge(cartridge) && cutout.step(0.25, 2.0, 1.0, false))
            ways.add(new Way("recover overloaded cutout cartridge",
                List.of(one(Eln.findItemStack(DistributionKind.CUTOUT_SINGLE.getTitle(), 1)), one(cartridge)),
                one(cutout.removeCartridge())));

        // A survival spool places a metre. Removing that actual cable part returns scrap of the same metal and mass.
        var spool = Eln.findItemStack("Copper 12 AWG Cable 600V", 1);
        if (GenericItemBlockUsingDamageDescriptor.getDescriptor(spool) instanceof UtilityCableDescriptor cable)
            ways.add(new Way("remove a placed metre of utility cable", List.of(one(spool)),
                one(UtilityCables.INSTANCE.scrap(cable, 1.0))));
    }

    private static void addKitchen(List<Way> ways, ServerLevel level, KitchenType type, ItemStack input, ItemStack water) {
        var inventory = new SimpleContainer(3);
        inventory.setItem(0, input);
        inventory.setItem(1, water);
        var recipe = KitchenRecipe.Companion.find(level, type, inventory);
        if (recipe == null || !recipe.canFit(inventory)) return;
        List<Set<Item>> requirements = new ArrayList<>(List.of(one(Eln.findItemStack(type.getTitle(), 1)), one(input)));
        if (recipe.getWater()) requirements.add(one(water));
        ways.add(new Way("powered " + type.getTitle(), requirements, one(recipe.getOutput())));
    }

    static void addCrafting(List<Way> ways, String src, net.minecraft.world.item.crafting.Recipe<?> r, net.minecraft.util.context.ContextMap c) {
        for (RecipeDisplay d : r.display()) {
            List<Set<Item>> slots = new ArrayList<>();
            if (d instanceof ShapedCraftingRecipeDisplay s) s.ingredients().forEach(x -> { var i = items(x, c); if (!i.isEmpty()) slots.add(i); });
            else if (d instanceof ShapelessCraftingRecipeDisplay s) s.ingredients().forEach(x -> slots.add(items(x, c)));
            ways.add(new Way(src, slots, items(d.result(), c)));
        }
    }
}
