package mods.eln.gametest.cases;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import mods.eln.fluid.FluidPlacement;
import mods.eln.fluid.FluidSaves;
import mods.eln.fluid.FluidWorld;
import mods.eln.gametest.ListeningPlayer;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.misc.Direction;
import mods.eln.node.voxel.PipePart;
import mods.eln.node.voxel.SafetyValvePart;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.NuclearPanelEntity;
import mods.eln.oil.ElectricHeaterElement;
import mods.eln.oil.SteamGeneratorElement;
import mods.eln.oil.SubmersiblePumpElement;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.NuclearReactorContent;
import mods.eln.nuclear.hazard.NuclearWasteInputs;
import mods.eln.nuclear.NuclearReactorController;
import mods.eln.nuclear.NuclearReactorControls;
import mods.eln.nuclear.NuclearReactorFootprint;
import mods.eln.nuclear.NuclearReactorFragment;
import mods.eln.nuclear.NuclearReactorInventory;
import mods.eln.nuclear.NuclearReactorMenu;
import mods.eln.nuclear.NuclearReactorState;
import mods.eln.nuclear.NuclearReactorStatus;
import mods.eln.nuclear.NuclearReactorWork;
import mods.eln.nuclear.hazard.NuclearDetectorReading;
import mods.eln.nuclear.hazard.NuclearWasteContents;
import mods.eln.nuclear.hazard.NuclearWasteLockerContent;
import mods.eln.nuclear.hazard.NuclearWasteLockerEntity;
import mods.eln.nuclear.hazard.NuclearDosimeterItem;
import mods.eln.nuclear.hazard.NuclearDosimeterText;
import mods.eln.nuclear.hazard.NuclearHazardData;
import mods.eln.nuclear.hazard.NuclearHazardSettings;
import mods.eln.nuclear.hazard.NuclearHazards;
import mods.eln.sim.fluid.EaUnits;
import mods.eln.sim.fluid.FluidEdge;
import mods.eln.sim.fluid.SpeciesRegistry;
import mods.eln.sim.fluid.Water;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.IntTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.players.NameAndId;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class NuclearReactorCases {
    private static final net.minecraft.core.Direction UP = net.minecraft.core.Direction.UP;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private NuclearReactorCases() {}

    public static void addTo(List<TestCase> cases) {
        cases.add(new Formation(Direction.XN, 270));
        cases.add(new Formation(Direction.XP, 90));
        cases.add(new Formation(Direction.ZN, 0));
        cases.add(new Formation(Direction.ZP, 180));
        cases.add(new Plant());
        cases.add(new TurbinePlant(0));
        for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
            cases.add(new TurbinePlant(grade));
            cases.add(new IndustrialPlant(grade));
        }
        cases.add(new IndustrialTurbineRelief());
        cases.add(new LinkedPanels());
        cases.add(new Reload());
        cases.add(new ProtectedPlacement());
        cases.add(new SpentBackpressure());
        cases.add(new ChunkEviction());
        cases.add(new RegistryAdditions());
        cases.add(new SupportRequired());
        cases.add(new Overlap());
        cases.add(new LiquidObstruction());
        cases.add(new ForeignFragment());
        cases.add(new UnloadedLookup());
        cases.add(new FragmentOrphanCleanup());
        cases.add(new AutomationGrades());
        cases.add(new DedicatedItemPorts());
        cases.add(new AutomationRollback());
        cases.add(new ControlAuthorization());
        cases.add(new ControlAccess());
        cases.add(new ActionCodec());
        cases.add(new WaterFace());
        cases.add(new NativeWaterFilter());
        cases.add(new UnprimedNativeFeed());
        cases.add(new HazardAdapter());
    }

    private interface Fixture extends TestCase {
        @Override default int width() { return 9; }
        @Override default int height() { return 7; }
        @Override default int depth() { return 7; }
        @Override default int floorDepth() { return 7; }
        default BlockPos origin(TestContext ctx) { return ctx.at(4, 1, 3); }
    }

    private record Formation(Direction front, float yaw) implements Fixture {
        @Override public String id() { return "nuclear_reactor_formation_" + front.name().toLowerCase(Locale.ROOT); }

        @Override
        public void build(TestContext ctx) {
            BlockPos origin = origin(ctx);
            var footprint = new NuclearReactorFootprint(origin, front);
            var obstruction = footprint.at(2, 2, 1);
            ctx.level().setBlockAndUpdate(obstruction, Blocks.OBSIDIAN.defaultBlockState());
            ItemStack kit = NuclearReactorContent.KIT.toStack().copyWithCount(2);
            tryPlace(ctx, origin, yaw, kit, false);
            ctx.check("placement obstruction causes no partial reservation",
                kit.getCount() == 2 && ctx.level().getBlockState(obstruction).is(Blocks.OBSIDIAN)
                    && footprint.cells().stream().filter(p -> !p.equals(obstruction)).allMatch(ctx.level()::isEmptyBlock), "");
            ctx.level().removeBlock(obstruction, false);
            tryPlace(ctx, origin, yaw, kit, true);
            var reactor = owner(ctx, origin);
            ctx.check("one kit made one controller facing the player", kit.getCount() == 1 && reactor.footprint().front() == front, "");
            ctx.check("all 26 fragment entities save the same owner identity", footprint.cells().stream().filter(p -> !p.equals(origin))
                .allMatch(p -> ctx.level().getBlockEntity(p) instanceof NuclearReactorFragment fragment
                    && reactor.binding().equals(fragment.binding())), "");
        }

        @Override
        public void measure(TestContext ctx) {
            BlockPos origin = origin(ctx);
            var reactor = owner(ctx, origin);
            var prior = reactor.binding();
            var footprint = reactor.footprint();
            ctx.check("complete footprint becomes available", reactor.status().formed() && reactor.status().available(), reactor.status().toString());
            ctx.check("every rotated cell has Terra's solid shape for collision and selection", footprint.cells().stream()
                .allMatch(pos -> {
                    var state = ctx.level().getBlockState(pos);
                    var full = new AABB(BlockPos.ZERO);
                    return state.getShape(ctx.level(), pos).bounds().equals(full)
                        && state.getCollisionShape(ctx.level(), pos).bounds().equals(full);
                }), front.name());
            checkPort(ctx, footprint.waterInlet());
            checkPort(ctx, footprint.steamOutlet());
            for (var port : List.of(footprint.fuelInput(), footprint.spentOutput())) {
                var face = port.outward().toEnumFacing();
                var handler = ctx.level().getCapability(Capabilities.Item.BLOCK, port.position(), face);
                ctx.check("item capability rotates with its labeled exterior face",
                    handler != null && handler.size() == 1
                        && ctx.level().getCapability(Capabilities.Item.BLOCK, port.position(), face.getOpposite()) == null
                        && ctx.level().isEmptyBlock(port.position().relative(face)),
                    port.toString());
            }
            ctx.check("owner and ordinary fragments have no pipe ports",
                FluidPlacement.portsAt(ctx.level(), origin).isEmpty()
                    && FluidPlacement.portsAt(ctx.level(), footprint.at(2, 2, 1)).isEmpty(), "");
            ctx.level().setBlockAndUpdate(footprint.at(2, 2, 1), Blocks.OBSIDIAN.defaultBlockState());
            ctx.check("breaking the edge dismantles the owned fragments and preserves the replacement",
                !reactor.status().formed() && !reactor.status().available() && footprint.cells().stream()
                    .filter(p -> !p.equals(origin) && !p.equals(footprint.at(2, 2, 1))).allMatch(ctx.level()::isEmptyBlock)
                    && ctx.level().getBlockState(footprint.at(2, 2, 1)).is(Blocks.OBSIDIAN), "");
            ctx.level().removeBlock(footprint.at(2, 2, 1), false);
            ctx.level().removeBlock(origin, false);
            tryPlace(ctx, origin, yaw, NuclearReactorContent.KIT.toStack(), true);
            ctx.check("a replacement at the same address has a new identity",
                NuclearReactorController.resolve(ctx.level(), prior) == null && !owner(ctx, origin).binding().equals(prior), "");
            ctx.level().destroyBlock(origin, true);
            var drops = ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(origin).inflate(2),
                item -> item.getItem().is(NuclearReactorContent.KIT.get()));
            ctx.check("normal owner break returns one kit and clears the footprint",
                drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 1
                    && footprint.cells().stream().allMatch(ctx.level()::isEmptyBlock), "");
            drops.forEach(ItemEntity::discard);
        }
    }

    private static void checkPort(TestContext ctx, NuclearReactorFootprint.Port location) {
        var ports = FluidPlacement.portsAt(ctx.level(), location.position());
        ctx.check("native port points out of " + location.position(),
            ports.size() == 1 && ports.getFirst().pos() == location.position().asLong()
                && ports.getFirst().face() == location.outward().toEnumFacing().get3DDataValue()
                && ports.getFirst().at() == mods.eln.sim.fluid.FluidDevice.FluidPort.CENTRE, ports.toString());
        var fragment = (NuclearReactorFragment) ctx.level().getBlockEntity(location.position());
        var tag = fragment.getUpdateTag(ctx.level().registryAccess());
        var receiver = (NuclearReactorFragment) NuclearReactorContent.FRAGMENT.get()
            .newBlockEntity(location.position(), fragment.getBlockState());
        receiver.onDataPacket(null, TagValueInput.create(ProblemReporter.DISCARDING, ctx.level().registryAccess(), tag));
        var received = receiver.portsAt(location.position().asLong());
        ctx.check("the fragment update packet publishes the routing face without owner data",
            received.size() == 1 && received.getFirst().face() == location.outward().toEnumFacing().get3DDataValue()
                && receiver.binding() == null && tag.keySet().equals(java.util.Set.of("cell", "port_face")), tag.toString());
    }

    private static final class Plant implements Fixture {
        private ServerPlayer player;
        private NuclearReactorMenu menu;
        private PipePart steam;
        private double originalSteamWater;
        private NuclearReactorController reactor;

        @Override public String id() { return "nuclear_reactor_native_plant"; }
        @Override public int ticks() { return 360; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            var footprint = reactor.footprint();
            var water = footprint.waterInlet();
            var feedPos = water.position().relative(water.outward().toEnumFacing());
            var steamPos = footprint.steamOutlet().position().above();
            PipeCases.lay(ctx, feedPos, 1, 8, 8, 0, 8, 8, 16);
            PipeCases.lay(ctx, steamPos, 1, 8, 0, 8, 8, 8, 8);
            var feed = pipe(ctx, feedPos);
            steam = pipe(ctx, steamPos);
            PipeCases.warm(ctx, steamPos, Water.TB + 15);
            ctx.after(4, () -> {
                FluidWorld.nodeFor(feed.fluid).fill(0.2, 3e5, Water.T_AMBIENT);
                originalSteamWater = FluidWorld.nodeFor(steam.fluid).mWater;
                ctx.check("both ports couple to real EA pipes", FluidWorld.plan(FluidWorld.devices()).couplings.stream()
                    .filter(c -> reactor.fluidPorts().contains(c.p()) || reactor.fluidPorts().contains(c.q())).count() == 2, "");
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                var item = ctx.level().getCapability(Capabilities.Item.BLOCK, reactor.getBlockPos(), UP);
                try (var tx = Transaction.openRoot()) {
                    ctx.check("automation rejects arbitrary items and accepts two assemblies",
                        item.insert(0, ItemResource.of(Items.STICK), 1, tx) == 0
                            && item.insert(0, ItemResource.of(NuclearContent.FUEL_ASSEMBLY.toStack()), 2, tx) == 2, "");
                    tx.commit();
                }
                menu = attachMenu(ctx, reactor, player);
                ctx.check("a mismatched session cannot start the reactor", !NuclearReactorControls.handle(player,
                    new NuclearReactorControls.Request(menu.containerId, UUID.randomUUID(), 0)), "");
                ctx.check("start spends exactly one assembly and publishes the state immediately", action(player, menu, 0)
                    && reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount() == 1
                    && reactor.status().state() == NuclearReactorState.RUNNING, reactor.status().toString());
                ctx.check("a second action in the same tick is rate limited", !action(player, menu, 1), "");
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var status = reactor.status();
            var delivered = FluidWorld.nodeFor(steam.fluid).mWater - originalSteamWater;
            ctx.check("the real steam pipe received water mass from the reactor", delivered > 0.00001 && status.steamMbPerSecond() > 0, delivered + " kg, " + status);
            ctx.check("active charge lost work and transferred shell heat into the native vessel",
                status.remainingWork() > 0 && status.remainingWork() < NuclearReactorWork.WORK_PER_GRADE && status.shellKelvin() > Water.TB
                    && status.water() > 0.405, status.toString());
            ctx.check("stop publishes cooldown without spending the queued item", action(player, menu, 1)
                && reactor.status().state() == NuclearReactorState.COOLDOWN
                && reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount() == 1, reactor.status().toString());
            player.containerMenu = player.inventoryMenu;
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class TurbinePlant implements Fixture {
        private final int qualificationGrade;
        private NuclearReactorController reactor;
        private SteamGeneratorElement turbine;
        private ElectricHeaterElement heater;
        private SubmersiblePumpElement pump;
        private double peakWatts;
        private double peakSteam;
        private double peakExhaust;
        private double initialHeaterTemperature;
        private double peakInlet;
        private double peakHeaterTemperature;
        private int stoppedWork;

        TurbinePlant(int qualificationGrade) {
            this.qualificationGrade = qualificationGrade;
        }

        @Override public String id() {
            return qualificationGrade == 0 ? "nuclear_reactor_turbine_load" : "nuclear_qualified_plant_grade_" + qualificationGrade;
        }

        @Override public int ticks() { return qualificationGrade == 0 ? 580 : 1040; }

        @Override
        public void build(TestContext ctx) {
            var player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            turbine = (SteamGeneratorElement) ctx.placeTransparent(12 + (82 << 6), ctx.at(2, 1, 3));
            heater = (ElectricHeaterElement) ctx.placeTransparent(82 << 6, ctx.at(3, 1, 3));
            turbine.front = Direction.XN;
            turbine.reconnect();
            heater.front = Direction.ZN;
            heater.reconnect();
            PipeCases.lay(ctx, ctx.at(5, 4, 3), 1, 8, 0, 8, 8, 8, 8, 0, 8, 8);
            for (int x = 3; x <= 4; x++) PipeCases.lay(ctx, ctx.at(x, 4, 3), 1, 0, 8, 8, 16, 8, 8);
            PipeCases.lay(ctx, ctx.at(2, 4, 3), 1, 16, 8, 8, 8, 8, 8, 8, 0, 8);
            for (int y = 2; y <= 3; y++) PipeCases.lay(ctx, ctx.at(2, y, 3), 1, 8, 0, 8, 8, 16, 8);

            if (qualificationGrade != 0) {
                var steamLine = ctx.voxelByEntity(ctx.at(3, 4, 3));
                String rejected = steamLine.addSafetyValveNear(.5, .64, .5);
                ctx.check("the native steam line accepts an upward relief fitting", rejected == null, String.valueOf(rejected));
                if (rejected == null) {
                    var valve = steamLine.parts.stream().filter(SafetyValvePart.class::isInstance)
                        .map(SafetyValvePart.class::cast).findFirst().orElseThrow();
                    valve.setPa = 12e5;
                }
                // Supply the side intake through a native pump so the charge needs no player refills.
                var water = reactor.footprint().waterInlet();
                var inletPipe = water.position().relative(water.outward().toEnumFacing());
                var pumpPos = inletPipe.east();
                var layout = new Wp10aCases.Layout(ctx, width());
                pump = PipeCases.pumpInWater(ctx, layout, 6, 1);
                layout.used.add(inletPipe);
                layout.feed(pumpPos, pump.front.left());
                PipeCases.lay(ctx, pumpPos.above(), 1, 8, 0, 8, 8, 8, 8, 0, 8, 8);
                PipeCases.lay(ctx, inletPipe.above(), 1, 16, 8, 8, 8, 8, 8, 8, 0, 8);
                PipeCases.lay(ctx, inletPipe, 1, 8, 16, 8, 8, 8, 8, 8, 8, 16);
            }

            ctx.after(4, () -> {
                initialHeaterTemperature = heater.thermal.Tc;
                ctx.check("cold turbine starts with zero delivered power", Math.abs(turbine.source.getEffectiveP()) < 0.001, "");
                for (int i = 0; i < 20; i++) fillBucket(ctx, reactor);
                var fuel = NuclearContent.FUEL_ASSEMBLY.toStack();
                int grade = qualificationGrade == 0 ? NuclearGrade.MAX : qualificationGrade;
                fuel.set(NuclearGrade.COMPONENT.get(), grade);
                reactor.inventory().setItem(NuclearReactorInventory.FUEL, fuel);
                var menu = attachMenu(ctx, reactor, player);
                var duration = (net.neoforged.neoforge.common.ModConfigSpec.IntValue) mods.eln.ElnConfig.SPEC
                    .getValues().get("nuclear.reactorFuelDurationTicks");
                int previous = duration.get();
                try {
                    // Keep the existing turbine qualification long enough to measure native steam and short enough to exhaust.
                    if (qualificationGrade != 0) duration.set(600);
                    ctx.check(qualificationGrade == 0 ? "wet cold reactor starts with a grade-three assembly"
                        : "wet cold reactor starts with the selected grade", action(player, menu, 0), reactor.status().toString());
                } finally {
                    duration.set(previous);
                }
                if (qualificationGrade != 0) {
                    ctx.check("one assembly is consumed and a repeated Start does not issue more work",
                        reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty()
                            && !action(player, menu, 0), reactor.status().toString());
                }
                player.containerMenu = player.inventoryMenu;
            });
            if (qualificationGrade != 0) {
                ctx.after(30, () -> ctx.check("the paid work reflects the selected assembly grade",
                    reactor.status().remainingWork() > qualificationGrade * (NuclearReactorWork.LEGACY_WORK_PER_GRADE - 160)
                        && reactor.status().remainingWork() < qualificationGrade * NuclearReactorWork.LEGACY_WORK_PER_GRADE,
                    reactor.status().toString()));
            }
            if (qualificationGrade == NuclearGrade.BASE) {
                ctx.after(44, () -> {
                    var menu = attachMenu(ctx, reactor, player);
                    ctx.check("manual Stop leaves paid work for a later start", action(player, menu, 1)
                        && reactor.status().state() == NuclearReactorState.COOLDOWN, reactor.status().toString());
                    player.containerMenu = player.inventoryMenu;
                });
                // Wait for the published telemetry to include the stopped work count.
                ctx.after(70, () -> stoppedWork = reactor.status().remainingWork());
                ctx.after(130, () -> {
                    var menu = attachMenu(ctx, reactor, player);
                    ctx.check("a cooled plant resumes its original charge with an empty fuel slot",
                        stoppedWork > 0 && reactor.status().remainingWork() == stoppedWork
                            && action(player, menu, 0) && reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty(),
                        reactor.status().toString());
                    player.containerMenu = player.inventoryMenu;
                });
            }
            int interval = qualificationGrade == 0 ? 20 : 5;
            for (int tick = 20; tick < ticks(); tick += interval) {
                ctx.after(tick, () -> {
                    peakWatts = Math.max(peakWatts, turbine.source.getEffectiveP());
                    peakSteam = Math.max(peakSteam, reactor.status().steamMbPerSecond());
                    peakExhaust = Math.max(peakExhaust, turbine.steamRate);
                    if (turbine.inlet != null) peakInlet = Math.max(peakInlet, turbine.inlet.P());
                    peakHeaterTemperature = Math.max(peakHeaterTemperature, heater.thermal.Tc);
                });
            }
        }

        @Override
        public void measure(TestContext ctx) {
            String result = String.format(Locale.ROOT,
                "%.3f mB/s out of reactor, %.3f mB/s used by turbine, %.3f W, heater %+.3f K, peak inlet %.2f bar",
                peakSteam, peakExhaust, peakWatts, heater.thermal.Tc - initialHeaterTemperature, peakInlet / 1e5);
            ctx.check("reactor steam drives an existing turbine and delivers electrical power to the heater",
                peakSteam > 0 && peakExhaust > 0 && peakWatts > 0.1 && heater.thermal.Tc > initialHeaterTemperature
                    && !turbine.isBurnt() && !heater.isBurnt(), result);
            if (qualificationGrade != 0) {
                ctx.check("the existing feed pump runs from a separate supply",
                    pump.submerged && pump.speed == 1 && pump.motor.getP() > 50, pump.getWaila().toString());
                var status = reactor.status();
                var spent = reactor.inventory().getItem(NuclearReactorInventory.SPENT);
                ctx.check("the loaded relieved plant completes one charge with both machines present",
                    status.formed() && status.state() == NuclearReactorState.OFF && status.damage() == 0
                        && status.remainingWork() == 0 && spent.is(NuclearReactorContent.SPENT_ASSEMBLY.get())
                        && spent.getCount() == 1 && ctx.nodeAt(ctx.at(2, 1, 3)) != null && ctx.nodeAt(ctx.at(3, 1, 3)) != null
                        && peakInlet < 23e5 && !turbine.isBurnt() && !heater.isBurnt(),
                    String.format(Locale.ROOT, "%s, peak inlet %.2f bar, peak heater %.2f C, spent %s",
                        status, peakInlet / 1e5, peakHeaterTemperature, spent));
            }
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class IndustrialPlant implements Fixture {
        private final int grade;
        private NuclearReactorController reactor;
        private SteamGeneratorElement turbine;
        private SubmersiblePumpElement pump;
        private mods.eln.sim.mna.component.Resistor load;
        private double electricalJoules;
        private double pumpJoules;
        private double peakPressure;
        private double minimumLoad = Double.POSITIVE_INFINITY;
        private double minimumWater = 1;
        private int samples;

        IndustrialPlant(int grade) { this.grade = grade; }
        @Override public String id() { return "nuclear_industrial_plant_grade_" + grade; }
        @Override public int ticks() { return 1800; }

        @Override
        public void build(TestContext ctx) {
            var player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            turbine = (SteamGeneratorElement) ctx.placeTransparent(5340, ctx.at(2, 1, 3));
            load = new mods.eln.sim.mna.component.Resistor(turbine.load, null).setR(400.0 * 400 / (grade * 15_000));
            mods.eln.Eln.simulator.addElectricalComponent(load);
            PipeCases.lay(ctx, ctx.at(5, 4, 3), 2, 8, 0, 8, 8, 8, 8, 0, 8, 8);
            for (int x = 3; x <= 4; x++) PipeCases.lay(ctx, ctx.at(x, 4, 3), 2, 0, 8, 8, 16, 8, 8);
            PipeCases.lay(ctx, ctx.at(2, 4, 3), 2, 16, 8, 8, 8, 8, 8, 8, 0, 8);
            for (int y = 2; y <= 3; y++) PipeCases.lay(ctx, ctx.at(2, y, 3), 2, 8, 0, 8, 8, 16, 8);

            var water = reactor.footprint().waterInlet();
            var inlet = water.position().relative(water.outward().toEnumFacing());
            var pumpPos = inlet.east();
            var layout = new Wp10aCases.Layout(ctx, width());
            ctx.level().setBlockAndUpdate(pumpPos, Blocks.WATER.defaultBlockState());
            pump = (SubmersiblePumpElement) layout.device(5344, 6, 1);
            pump.front = Direction.XN;
            pump.reconnect();
            layout.used.add(inlet);
            layout.feed(pumpPos, pump.front.left(), 12 + (32 << 6), 400);
            PipeCases.lay(ctx, pumpPos.above(), 2, 8, 0, 8, 8, 8, 8, 0, 8, 8);
            PipeCases.lay(ctx, inlet.above(), 2, 16, 8, 8, 8, 8, 8, 8, 0, 8);
            PipeCases.lay(ctx, inlet, 2, 8, 16, 8, 8, 8, 8, 8, 8, 16);

            ctx.after(4, () -> {
                for (int i = 0; i < 20; i++) fillBucket(ctx, reactor);
                var fuel = NuclearContent.FUEL_ASSEMBLY.toStack();
                fuel.set(NuclearGrade.COMPONENT.get(), grade);
                reactor.inventory().setItem(NuclearReactorInventory.FUEL, fuel);
                var menu = attachMenu(ctx, reactor, player);
                ctx.check("native reactor loads industrial grade " + grade, action(player, menu, 0), reactor.status().toString());
                player.containerMenu = player.inventoryMenu;
            });
            for (int tick = 1200; tick < ticks(); tick++) ctx.after(tick, () -> {
                double watts = load.getP();
                electricalJoules += watts / 20;
                pumpJoules += pump.motor.getP() / 20;
                peakPressure = Math.max(peakPressure, turbine.inlet.P());
                minimumLoad = Math.min(minimumLoad, watts);
                minimumWater = Math.min(minimumWater, reactor.status().water());
                samples++;
            });
        }

        @Override
        public void measure(TestContext ctx) {
            try {
                double seconds = samples / 20.0;
                var status = reactor.status();
                String report = String.format(Locale.ROOT, "grade %d, gross %.1f W, net %.1f W, minimum %.1f W, pump %.1f W, water %.2f, inlet %.2f bar, %s",
                    grade, electricalJoules / seconds, (electricalJoules - pumpJoules) / seconds, minimumLoad,
                    pumpJoules / seconds, minimumWater, peakPressure / 1e5, status);
                ctx.check("30 seconds of sustained native steam and electrical generation above the corresponding APS diesel",
                    (electricalJoules - pumpJoules) / seconds > new int[] {8000, 18000, 32000}[grade - 1] && minimumLoad > grade * 8000
                        && !pump.isBurnt() && !turbine.isBurnt() && status.damage() == 0 && status.state() == NuclearReactorState.RUNNING,
                    report);
            } finally {
                mods.eln.Eln.simulator.removeElectricalComponent(load);
                ctx.level().removeBlock(reactor.getBlockPos(), false);
            }
        }
    }

    private static final class IndustrialTurbineRelief implements Fixture {
        private SteamGeneratorElement turbine;
        private double initialWater, initialEnergy;

        @Override public String id() { return "nuclear_industrial_turbine_inlet_relief"; }
        @Override public int ticks() { return 34; }

        @Override
        public void build(TestContext ctx) {
            turbine = (SteamGeneratorElement) ctx.placeTransparent(5340, origin(ctx));
            ctx.check("industrial turbine relief operates with its throttle closed", turbine.controls.setLocalThrottle(0), "");
            ctx.after(4, () -> {
                double temperature = 525;
                turbine.inlet.fill(0, 0, temperature);
                EaUnits.addWater(turbine.inlet, 19e5 * turbine.inlet.volume / (Water.R_V * temperature), temperature, true);
                initialWater = turbine.inlet.mWater;
                initialEnergy = turbine.inlet.energy;
                ctx.check("test charge starts above relief setting and below casing failure", turbine.inlet.P() > 16e5
                    && turbine.inlet.P() < 25e5, Double.toString(turbine.inlet.P()));
            });
        }

        @Override
        public void measure(TestContext ctx) {
            // Each solve can clear the surge in one tick. Check the only open outlet and what the inlet actually lost.
            var edges = FluidWorld.edgesOf(turbine.inlet);
            ctx.check("the closed nozzle leaves the native relief as the only open inlet outlet",
                edges.size() == 2 && edges.stream().anyMatch(edge -> edge.a == turbine.inlet && edge.b.fixed
                    && edge.kind == FluidEdge.Kind.REGULATOR && edge.relief && edge.setPa == 14e5)
                    && edges.stream().anyMatch(edge -> edge.kind == FluidEdge.Kind.TURBINE && edge.open == 0),
                edges.toString());
            ctx.check("the native inlet relief releases steam and heat without making electricity",
                initialWater - turbine.inlet.mWater > .1 && initialEnergy - turbine.inlet.energy > 200_000
                    && turbine.inlet.P() < 15e5 && !turbine.isBurnt() && Math.abs(turbine.source.getEffectiveP()) < 1,
                "%s Pa, vented %s kg and %s J, turbine %s W".formatted(turbine.inlet.P(), initialWater - turbine.inlet.mWater,
                    initialEnergy - turbine.inlet.energy, turbine.source.getEffectiveP()));
        }
    }

    private static final class LinkedPanels implements Fixture {
        private NuclearReactorController reactor;
        private ServerPlayer player;
        private BlockPos consolePos;
        private BlockPos annunciatorPos;
        private boolean started;
        private boolean stopped;
        private NuclearPanelEntity reattachedAnnouncer;
        private NuclearPanelEntity originalConsole;

        @Override public String id() { return "nuclear_reactor_linked_panels"; }
        @Override public int ticks() { return 26; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            consolePos = ctx.at(2, 1, 3);
            annunciatorPos = ctx.at(2, 1, 5);
            placePanel(ctx, consolePos, NuclearReactorContent.CONTROL_PANEL_ITEM.toStack(), 270);
            placePanel(ctx, annunciatorPos, NuclearReactorContent.ANNUNCIATOR_ITEM.toStack(), 0);
            ctx.after(4, () -> {
                var console = panel(ctx, consolePos);
                var announcer = panel(ctx, annunciatorPos);
                ctx.check("normal panel item use links both devices to the live owner",
                    reactor.binding().equals(console.target()) && reactor.binding().equals(announcer.target())
                        && console.status().available() && announcer.status().available(), "");
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(NuclearReactorInventory.FUEL, NuclearContent.FUEL_ASSEMBLY.toStack());
                var viewer = ctx.player();
                viewer.setPos(Vec3.atCenterOf(consolePos.west()));
                press(ctx, viewer, 5);
                ctx.check("a nearby unauthorized physical start leaves fuel and state alone",
                    reactor.status().state() == NuclearReactorState.OFF && !reactor.inventory().getItem(0).isEmpty(), "");
                press(ctx, player, 5);
                started = reactor.status().state() == NuclearReactorState.RUNNING;
                ctx.check("owner's Start button reaches the running state", started, reactor.status().toString());
            });
            ctx.after(9, () -> {
                originalConsole = panel(ctx, consolePos);
                for (var pos : List.of(consolePos, annunciatorPos)) {
                    var panel = panel(ctx, pos);
                    var tag = panel.getUpdateTag(ctx.level().registryAccess());
                    var block = panel.getBlockState().getBlock();
                    var receiver = (NuclearPanelEntity) ((net.minecraft.world.level.block.EntityBlock) block)
                        .newBlockEntity(pos, panel.getBlockState());
                    receiver.onDataPacket(null, TagValueInput.create(ProblemReporter.DISCARDING, ctx.level().registryAccess(), tag));
                    ctx.check("the panel update packet delivers running status without a target address",
                        tag.keySet().equals(java.util.Set.of("status", "link_state", "display_state"))
                            && tag.getStringOr("link_state", "").equals("linked") && receiver.status().state() == NuclearReactorState.RUNNING && receiver.target() == null, tag.toString());
                    var saved = panel.saveWithFullMetadata(ctx.level().registryAccess());
                    var restored = (NuclearPanelEntity) BlockEntity.loadStatic(pos, panel.getBlockState(), saved,
                        ctx.level().registryAccess());
                    ctx.check("panel save restores identity without persisting telemetry",
                        restored != null && reactor.binding().equals(restored.target()) && !restored.status().available(), saved.toString());
                    if (pos.equals(annunciatorPos) && restored != null) {
                        ctx.level().removeBlockEntity(pos);
                        ctx.level().setBlockEntity(restored);
                        reattachedAnnouncer = restored;
                        ctx.check("native annunciator replacement retains its target and starts without telemetry",
                            panel.isRemoved() && reactor.binding().equals(restored.target())
                                && !restored.status().available(), saved.toString());
                    }
                }
            });
            ctx.after(12, () -> {
                var installed = panel(ctx, annunciatorPos);
                ctx.check("the reloaded annunciator polls its still-running target",
                    installed == reattachedAnnouncer && installed.status().available()
                        && installed.status().state() == NuclearReactorState.RUNNING, installed.status().toString());
            });
            ctx.after(13, () -> {
                // Grade 1 accrues one residual unit per running tick and spends three per cooldown tick.
                // Stop after the reload's running control and sample cooldown before its small reserve drains.
                press(ctx, player, 11);
                stopped = reactor.status().state() == NuclearReactorState.COOLDOWN;
                ctx.check("physical Stop leaves a positive cooldown window", stopped, reactor.status().toString());
            });
            ctx.after(14, () -> {
                var installed = panel(ctx, annunciatorPos);
                ctx.check("qwen panel-live-reload-fixture",
                    reattachedAnnouncer != null && installed == reattachedAnnouncer
                        && reactor.binding().equals(installed.target())
                        && installed.status().available()
                        && installed.status().state() == NuclearReactorState.COOLDOWN,
                    installed.status().toString());
                ctx.check("panel-live-reload leaves the console entity untouched",
                    panel(ctx, consolePos) == originalConsole, "");
            });
            ctx.after(16, () -> {
                ctx.level().removeBlock(reactor.getBlockPos(), false);
                tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            });
        }

        private void placePanel(TestContext ctx, BlockPos pos, ItemStack stack, float yaw) {
            player.setYRot(yaw);
            player.setPos(Vec3.atCenterOf(pos.west()));
            player.setItemInHand(HAND, stack);
            var front = net.minecraft.core.Direction.WEST;
            var ownerPos = reactor.getBlockPos();
            var ownerHit = new BlockHitResult(Vec3.atCenterOf(ownerPos).relative(front, .5), front, ownerPos, false);
            player.setShiftKeyDown(true);
            try {
                ctx.check("sneak-use programs the panel item", stack.useOn(new UseOnContext(player, HAND, ownerHit)).consumesAction(), "");
            } finally {
                player.setShiftKeyDown(false);
            }
            var below = pos.below();
            var placeHit = new BlockHitResult(Vec3.atCenterOf(below).relative(UP, .5), UP, below, false);
            ctx.check("normal item use places the bound panel", stack.useOn(new UseOnContext(player, HAND, placeHit)).consumesAction(), "");
            player.setItemInHand(HAND, ItemStack.EMPTY);
        }

        private void press(TestContext ctx, ServerPlayer player, int zPixels) {
            player.setPos(Vec3.atCenterOf(consolePos.west()));
            var hit = new BlockHitResult(Vec3.atLowerCornerOf(consolePos).add(.7 / 16, 7.0 / 16, zPixels / 16.0),
                net.minecraft.core.Direction.WEST, consolePos, false);
            ctx.level().getBlockState(consolePos).useWithoutItem(ctx.level(), player, hit);
        }

        private NuclearPanelEntity panel(TestContext ctx, BlockPos pos) {
            return (NuclearPanelEntity) Objects.requireNonNull(ctx.level().getBlockEntity(pos));
        }

        @Override
        public void measure(TestContext ctx) {
            ctx.check("physical buttons act separately and both devices reject a replacement at the same coordinates",
                started && stopped && List.of(consolePos, annunciatorPos).stream().map(pos -> panel(ctx, pos))
                    .allMatch(panel -> !panel.status().available() && panel.status().remainingWork() == 0), "");
            var level = ctx.level();
            var replacement = owner(ctx, origin(ctx));
            for (var pos : List.of(consolePos, annunciatorPos)) {
                var device = panel(ctx, pos);
                var face = net.minecraft.core.Direction.WEST;
                var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, .5), face, pos, false);
                ctx.check("a broken or replaced reactor is explicitly unavailable",
                    device.getUpdateTag(level.registryAccess()).getStringOr("link_state", "").equals("unavailable"), "");
                var visitor = ctx.player();
                visitor.setItemInHand(HAND, ItemStack.EMPTY);
                visitor.setPos(Vec3.atCenterOf(pos.west()));
                visitor.setShiftKeyDown(true);
                try {
                    level.getBlockState(pos).useWithoutItem(level, visitor, hit);
                    ctx.check("an unrelated nearby player cannot clear the binding", device.target() != null, "");
                } finally {
                    visitor.setShiftKeyDown(false);
                }
                player.setItemInHand(HAND, ItemStack.EMPTY);
                player.setPos(Vec3.atCenterOf(pos.west()));
                player.setShiftKeyDown(true);
                try {
                    level.getBlockState(pos).useWithoutItem(level, player, hit);
                    ctx.check("installer can unlink either type with an empty hand",
                        device.target() == null && device.getUpdateTag(level.registryAccess()).getStringOr("link_state", "").equals("unlinked"), "");
                    var stack = (pos.equals(consolePos) ? NuclearReactorContent.CONTROL_PANEL_ITEM
                        : NuclearReactorContent.ANNUNCIATOR_ITEM).toStack();
                    player.setItemInHand(HAND, stack);
                    var reactorHit = new BlockHitResult(Vec3.atCenterOf(replacement.getBlockPos()).relative(face, .5),
                        face, replacement.getBlockPos(), false);
                    stack.useOn(new UseOnContext(player, HAND, reactorHit));
                    stack.useOn(new UseOnContext(player, HAND, hit));
                    ctx.check("a normally bound item relinks the installed device without consuming or replacing it",
                        device == panel(ctx, pos) && replacement.binding().equals(device.target()) && stack.getCount() == 1, "");
                } finally {
                    player.setItemInHand(HAND, ItemStack.EMPTY);
                    player.setShiftKeyDown(false);
                }
            }
            ctx.level().removeBlock(reactor.getBlockPos(), false);
            ctx.level().removeBlock(consolePos, false);
            ctx.level().removeBlock(annunciatorPos, false);
        }
    }

    private static final class Reload implements Fixture {
        private NuclearReactorController reactor;
        private NuclearReactorBinding binding;
        private NuclearReactorMenu oldMenu;
        private int remaining;
        private ServerPlayer player;

        @Override public String id() { return "nuclear_reactor_reload_and_sync"; }
        @Override public int ticks() { return 28; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            binding = reactor.binding();
            ctx.after(3, () -> {
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack().copyWithCount(2));
                oldMenu = attachMenu(ctx, reactor, player);
                ctx.check("valid button request through open menu starts the owner", action(player, oldMenu, 0), "");
            });
            ctx.after(13, () -> {
                var world = ctx.level();
                var saved = reactor.saveWithFullMetadata(world.registryAccess());
                var nuclear = saved.getCompoundOrEmpty("nuclear");
                remaining = nuclear.getCompoundOrEmpty("active_charge").getIntOr("remaining_work", 0);
                ctx.check("live work and residual save beside the controller UUID", remaining > 0 && remaining < NuclearReactorWork.WORK_PER_GRADE
                    && nuclear.getIntOr("residual_work", 0) > 0 && nuclear.getStringOr("state", "").equals("RUNNING"), nuclear.toString());
                reactor = restore(ctx, reactor, saved);
            });
        }

        @Override
        public void measure(TestContext ctx) {
            try {
                var status = reactor.status();
                ctx.check("native block entity reload retains the loaded owner's identity and does not resume active heat",
                    NuclearReactorController.resolve(ctx.level(), binding) == reactor && status.available()
                    && status.state() != NuclearReactorState.RUNNING && status.remainingWork() == remaining
                    && reactor.inventory().getItem(0).getCount() == 1, status.toString());
                var wire = reactor.getUpdateTag(ctx.level().registryAccess());
                var snapshot = NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, wire.get("status")).result().orElse(null);
                ctx.check("public update carries status and has no private save or inventory content",
                    wire.keySet().equals(java.util.Set.of("status", "display_state")) && status.equals(snapshot), wire.toString());
                var crossDimension = new NuclearReactorBinding(Identifier.parse("minecraft:the_nether"), binding.position(), binding.identity());
                ctx.check("remote reads reject another dimension and a target outside the link range",
                    !NuclearReactorControls.read(ctx.level(), binding.position(), crossDimension).available()
                        && !NuclearReactorControls.read(ctx.level(), binding.position().east(65), binding).available(), "");
                ctx.check("reload invalidates the earlier menu and its inventory view", !oldMenu.stillValid(player)
                    && !action(player, oldMenu, 0), "");
                var menu = attachMenu(ctx, reactor, player);
                ctx.check("the earlier menu token cannot replay when the window ID is reused",
                    oldMenu.containerId == menu.containerId && !action(player, oldMenu, 0), "");
                BlockPos access = binding.position().west(2);
                var remote = new NuclearReactorMenu(24, player.getInventory(), reactor, access, UUID.randomUUID(),
                    (level, pos, target) -> level == ctx.level() && pos.equals(access) && target.equals(binding));
                player.containerMenu = remote;
                ctx.check("external session can stop the same owner without opening inventory slots",
                    remote.slots.isEmpty() && remote.stillValid(player) && action(player, remote, 1), "");
            } finally {
                player.containerMenu = player.inventoryMenu;
                ctx.level().removeBlock(reactor.getBlockPos(), false);
            }
        }
    }

    private static final class ProtectedPlacement implements Fixture {
        @Override public String id() { return "nuclear_reactor_protected_placement"; }
        @Override public int ticks() { return 5; }

        @Override
        public void build(TestContext ctx) {
            var origin = origin(ctx);
            var footprint = new NuclearReactorFootprint(origin, Direction.XN);
            var kit = NuclearReactorContent.KIT.toStack();
            Consumer<BlockEvent.EntityMultiPlaceEvent> deny = event -> {
                var snapshots = event.getReplacedBlockSnapshots();
                if (event.getLevel() != ctx.level() || snapshots.stream().noneMatch(s -> s.getPos().equals(origin))) return;
                ctx.check("NeoForge sees the entire provisional footprint", snapshots.size() == 27, snapshots.size() + " snapshots");
                event.setCanceled(true);
            };
            NeoForge.EVENT_BUS.addListener(deny);
            try {
                tryPlace(ctx, origin, 270, kit, false);
            } finally {
                NeoForge.EVENT_BUS.unregister(deny);
            }
            ctx.check("permission cancellation restores all cells and the original kit",
                kit.getCount() == 1 && footprint.cells().stream().allMatch(p ->
                    ctx.level().isEmptyBlock(p) && ctx.level().getBlockEntity(p) == null), "");
        }

        @Override
        public void measure(TestContext ctx) {
            ctx.check("cancelled placement never joins the simulation", FluidWorld.devices().stream()
                .noneMatch(d -> d instanceof NuclearReactorController c && c.getBlockPos().equals(origin(ctx))), "");
        }
    }

    private static final class SpentBackpressure implements Fixture {
        private NuclearReactorController reactor;
        private ServerPlayer player;
        private int outputLimit;

        @Override public String id() { return "nuclear_reactor_spent_backpressure"; }
        @Override public int ticks() { return 29; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            ctx.after(3, () -> {
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack().copyWithCount(2));
                var spent = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
                outputLimit = spent.getMaxStackSize();
                reactor.inventory().setItem(1, spent.copyWithCount(outputLimit));
                var menu = attachMenu(ctx, reactor, player);
                ctx.check("loaded owner consumes one assembly before the reload", action(player, menu, 0), "");
                var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                var nuclear = saved.getCompoundOrEmpty("nuclear");
                nuclear.putString("state", "OFF");
                nuclear.getCompoundOrEmpty("active_charge").putInt("remaining_work", 1);
                reactor = restore(ctx, reactor, saved);
            });
            ctx.after(10, () -> {
                var menu = attachMenu(ctx, reactor, player);
                ctx.check("rearming a short saved charge leaves the remaining input untouched", action(player, menu, 0)
                    && reactor.inventory().getItem(0).getCount() == 1, "");
            });
            ctx.after(19, () -> {
                var before = reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear");
                ctx.check("a full spent slot retains one pending result", before.getBooleanOr("pending_spent", false)
                    && reactor.inventory().getItem(1).getCount() == outputLimit, before.toString());
                ctx.check("a blocked pending result refuses a new START", !action(player, (NuclearReactorMenu) player.containerMenu, 0), "");
                reactor.inventory().removeItem(1, 1);
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear");
            ctx.check("space delivers exactly one spent item and clears pending state",
                !saved.getBooleanOr("pending_spent", true) && reactor.inventory().getItem(1).getCount() == outputLimit
                    && reactor.inventory().getItem(0).getCount() == 1, saved.toString());
            player.containerMenu = player.inventoryMenu;
            reactor.inventory().clearContent();
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class ChunkEviction implements Fixture {
        private static final BlockPos ORIGIN = new BlockPos(1_040_015, 200, 1_040_006);
        private final NuclearReactorFootprint footprint = new NuclearReactorFootprint(ORIGIN, Direction.XN);
        private final ChunkPos left = new ChunkPos(ORIGIN.getX() >> 4, ORIGIN.getZ() >> 4);
        private final ChunkPos right = new ChunkPos((ORIGIN.getX() + 2) >> 4, ORIGIN.getZ() >> 4);
        private NuclearReactorController prior;
        private NuclearReactorFragment priorInlet;
        private NuclearReactorBinding binding;
        private int savedWork;
        private final BlockPos lockerPos = ORIGIN.offset(-3, 0, 3);
        private NuclearWasteLockerEntity locker;
        private ResourceHandler<ItemResource> lockerCap;
        private ItemStack stored;

        @Override public String id() { return "nuclear_reactor_chunk_eviction"; }
        @Override public int ticks() { return 285; }

        @Override
        public void build(TestContext ctx) {
            loadHousing(ctx);
            for (BlockPos pos : footprint.cells()) {
                if (pos.getY() == ORIGIN.getY()) ctx.floor(pos.below());
            }
            var player = ctx.listener();
            tryPlace(ctx, player, ORIGIN, 270, NuclearReactorContent.KIT.toStack(), true);
            prior = owner(ctx, ORIGIN);
            priorInlet = (NuclearReactorFragment) ctx.level().getBlockEntity(footprint.waterInlet().position());
            binding = prior.binding();
            ctx.floor(lockerPos.below());
            var lockerState = NuclearWasteLockerContent.BLOCK.get().defaultBlockState();
            ctx.level().setBlockAndUpdate(lockerPos, lockerState);
            locker = (NuclearWasteLockerEntity) ctx.level().getBlockEntity(lockerPos);
            lockerCap = Objects.requireNonNull(ctx.level().getCapability(Capabilities.Item.BLOCK, lockerPos, UP));
            stored = NuclearEquipmentFixtures.spent(2, "Eviction fixture assembly");
            try (var tx = Transaction.openRoot()) {
                ctx.check("locker starts with a committed component-bearing stack",
                    lockerCap.insert(0, ItemResource.of(stored), 2, tx) == 2, "");
                tx.commit();
            }
            ctx.after(30, () -> {
                var menu = attachMenu(ctx, prior, player);
                ctx.check("both housing columns are ready for native operation", prior.status().available()
                    && priorInlet != null && binding.equals(priorInlet.binding()), prior.status().toString());
                for (int i = 0; i < 12; i++) fillBucket(ctx, prior);
                prior.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack());
                ctx.check("cross-chunk housing starts while both chunks are loaded", !left.equals(right) && action(player, menu, 0), "");
            });
            ctx.after(65, () -> {
                var status = prior.status();
                ctx.check("active work remains when both fixture tickets are released",
                    status.state() == NuclearReactorState.RUNNING && status.remainingWork() > 0, status.toString());
                var reading = NuclearHazards.reading(ctx.level(), ORIGIN, HazardAdapter.ENABLED);
                ctx.check("loaded reactor contributes a positive detector sample before eviction",
                    reading.available() && reading.points() > 0, reading.toString());
                player.containerMenu = player.inventoryMenu;
                releaseHousing(ctx);
            });
            ctx.after(220, () -> {
                var chunks = ctx.level().getChunkSource();
                // Flush Minecraft's pending saves and unloads even if the test batch consumed the tick's idle time.
                chunks.save(true);
                boolean leftUnloaded = chunks.getChunkNow(left.x(), left.z()) == null;
                boolean rightUnloaded = chunks.getChunkNow(right.x(), right.z()) == null;
                var ticketStorage = chunks.getDataStorage().computeIfAbsent(TicketStorage.TYPE);
                ctx.check("both housing chunks really evict", prior.isRemoved() && priorInlet != null
                    && priorInlet.isRemoved() && leftUnloaded && rightUnloaded,
                    "controller removed=" + prior.isRemoved() + ", left unloaded=" + leftUnloaded
                        + ", right unloaded=" + rightUnloaded + ", left tickets=" + ticketStorage.getTickets(left.pack())
                        + ", right tickets=" + ticketStorage.getTickets(right.pack()));
                var resolved = NuclearReactorController.resolve(ctx.level(), binding);
                ctx.check("passive lookup keeps both housing chunks unloaded", resolved == null
                    && chunks.getChunkNow(left.x(), left.z()) == null && chunks.getChunkNow(right.x(), right.z()) == null, "");
                var beforeLeft = List.copyOf(ticketStorage.getTickets(left.pack()));
                var beforeRight = List.copyOf(ticketStorage.getTickets(right.pack()));
                var reading = NuclearHazards.reading(ctx.level(), ORIGIN, HazardAdapter.ENABLED);
                ctx.check("qwen hazard-source-eviction", leftUnloaded && rightUnloaded && !reading.available() && reading.points() == 0
                    && chunks.getChunkNow(left.x(), left.z()) == null && chunks.getChunkNow(right.x(), right.z()) == null
                    && beforeLeft.equals(List.copyOf(ticketStorage.getTickets(left.pack())))
                    && beforeRight.equals(List.copyOf(ticketStorage.getTickets(right.pack()))), reading.toString());
                ctx.check("eviction invalidates the held locker handler", locker.isRemoved() && !locker.bin().available()
                    && NuclearEquipmentFixtures.refuses(lockerCap, ItemResource.of(stored))
                    && chunks.getChunkNow(left.x(), left.z()) == null, "");
                savedWork = prior.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear")
                    .getCompoundOrEmpty("active_charge").getIntOr("remaining_work", 0);
            });
            ctx.after(245, () -> {
                var chunks = ctx.level().getChunkSource();
                ctx.check("both housing columns stay unloaded across offline ticks",
                    chunks.getChunkNow(left.x(), left.z()) == null && chunks.getChunkNow(right.x(), right.z()) == null, "");
                loadHousing(ctx);
            });
        }

        @Override
        public void measure(TestContext ctx) {
            try {
                var fresh = owner(ctx, ORIGIN);
                var status = fresh.status();
                ctx.check("world reload restores ownership without a charge backlog or automatic rearm",
                    fresh != prior && NuclearReactorController.resolve(ctx.level(), binding) == fresh && status.available()
                        && status.state() != NuclearReactorState.RUNNING && savedWork > 0 && status.remainingWork() == savedWork,
                    "work at eviction " + savedWork + ", " + status);
                var restored = (NuclearWasteLockerEntity) ctx.level().getBlockEntity(lockerPos);
                var items = ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(lockerPos).inflate(1));
                ctx.check("locker chunk reload preserves exact contents without emitting drops",
                    restored != null && restored != locker && restored.bin().available()
                        && ItemStack.matches(stored, restored.bin().contents().stack()) && items.isEmpty()
                        && NuclearEquipmentFixtures.refuses(lockerCap, ItemResource.of(stored)), "");
            } finally {
                if (ctx.level().getBlockEntity(lockerPos) instanceof NuclearWasteLockerEntity restored) {
                    restored.bin().restore(NuclearWasteContents.EMPTY);
                }
                ctx.level().removeBlock(lockerPos, false);
                ctx.level().removeBlock(lockerPos.below(), false);
                ctx.level().removeBlock(ORIGIN, false);
                for (BlockPos pos : footprint.cells()) {
                    if (pos.getY() == ORIGIN.getY()) ctx.level().removeBlock(pos.below(), false);
                }
                releaseHousing(ctx);
            }
        }

        private void loadHousing(TestContext ctx) {
            var world = ctx.level();
            var chunks = world.getChunkSource();
            // A full chunk can exist before its block entities are eligible to tick.
            for (ChunkPos chunk : List.of(left, right)) {
                var ready = chunks.addTicketAndLoadWithRadius(TicketType.FORCED, chunk, 2);
                world.getServer().managedBlock(ready::isDone);
                ready.join();
                world.waitForEntities(chunk, 0);
            }
        }

        private void releaseHousing(TestContext ctx) {
            for (ChunkPos chunk : List.of(left, right)) {
                ctx.level().getChunkSource().removeTicketWithRadius(TicketType.FORCED, chunk, 2);
            }
        }
    }

    /**
     * Registry additions: Stage 04 adds the controller's block, item, entity type and menu under
     * eln:nuclear_reactor, the fragment's block and entity type under eln:nuclear_reactor_fragment and the
     * ungraded spent assembly under eln:nuclear_spent_assembly, adds no fragment item, and the Stage 03
     * processors keep their transparent nodes 8300 and 8301.
     */
    private static final class RegistryAdditions implements Fixture {
        @Override public String id() { return "nuclear_reactor_registry_additions"; }

        @Override
        public void build(TestContext ctx) {
            var controller = Identifier.fromNamespaceAndPath("eln", "nuclear_reactor");
            var fragment = Identifier.fromNamespaceAndPath("eln", "nuclear_reactor_fragment");
            var spentId = Identifier.fromNamespaceAndPath("eln", "nuclear_spent_assembly");

            boolean controllerBlock = BuiltInRegistries.BLOCK.containsKey(controller)
                && BuiltInRegistries.BLOCK.getValue(controller) == NuclearReactorContent.CONTROLLER.get();
            boolean controllerItem = BuiltInRegistries.ITEM.containsKey(controller)
                && BuiltInRegistries.ITEM.getValue(controller) == NuclearReactorContent.KIT.get()
                && BuiltInRegistries.ITEM.getValue(controller) instanceof mods.eln.nuclear.NuclearReactorItem;
            boolean controllerType = BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(controller)
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(controller) == NuclearReactorContent.CONTROLLER_TYPE.get();
            boolean controllerMenu = BuiltInRegistries.MENU.containsKey(controller)
                && BuiltInRegistries.MENU.getValue(controller) == NuclearReactorContent.MENU.get();
            boolean fragmentBlock = BuiltInRegistries.BLOCK.containsKey(fragment)
                && BuiltInRegistries.BLOCK.getValue(fragment) == NuclearReactorContent.FRAGMENT.get();
            boolean fragmentType = BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(fragment)
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.getValue(fragment) == NuclearReactorContent.FRAGMENT_TYPE.get();
            var spent = BuiltInRegistries.ITEM.getOptional(spentId).orElse(null);
            boolean spentItem = spent == NuclearReactorContent.SPENT_ASSEMBLY.get()
                && !(spent instanceof mods.eln.nuclear.NuclearMaterialItem);
            boolean ungraded = spent != null && mods.eln.nuclear.NuclearGrade.read(new ItemStack(spent)).isEmpty();
            boolean noFragmentItem = !BuiltInRegistries.ITEM.containsKey(fragment);
            var d8300 = mods.eln.Eln.transparentNodeItem.getDescriptor(8300);
            var d8301 = mods.eln.Eln.transparentNodeItem.getDescriptor(8301);
            boolean nodes = d8300 instanceof mods.eln.nuclear.CentrifugeDescriptor && d8300.parentItemDamage == 8300
                && d8301 instanceof mods.eln.nuclear.RodFormerDescriptor && d8301.parentItemDamage == 8301
                && "Nuclear Centrifuge".equals(d8300.name) && "Nuclear Rod Former".equals(d8301.name)
                && "nuclear_centrifuge".equals(mods.eln.registry.ElnRegistry.nameOf("eln:transparent_node", 8300))
                && "nuclear_rod_former".equals(mods.eln.registry.ElnRegistry.nameOf("eln:transparent_node", 8301));

            ctx.check("qwen registry-additive-ids", controllerBlock && controllerItem && controllerType
                    && controllerMenu && fragmentBlock && fragmentType && spentItem && ungraded
                    && noFragmentItem && nodes,
                "controller block/item/type/menu=" + controllerBlock + "/" + controllerItem + "/" + controllerType
                    + "/" + controllerMenu + " fragment block/type=" + fragmentBlock + "/" + fragmentType
                    + " spent=" + spentItem + " ungraded=" + ungraded + " noFragmentItem=" + noFragmentItem
                    + " nodes=" + nodes);
            ctx.check("the controller's block, item, entity type and menu are registered under eln:nuclear_reactor",
                controllerBlock && controllerItem && controllerType && controllerMenu,
                "block=" + controllerBlock + " item=" + controllerItem + " type=" + controllerType + " menu=" + controllerMenu);
            ctx.check("the fragment's block and entity type are registered under eln:nuclear_reactor_fragment",
                fragmentBlock && fragmentType, "block=" + fragmentBlock + " type=" + fragmentType);
            ctx.check("the spent assembly is registered ungraded under eln:nuclear_spent_assembly",
                spentItem && ungraded, "spent=" + spentItem + " ungraded=" + ungraded);
            ctx.check("no fragment item is registered", noFragmentItem,
                "eln:nuclear_reactor_fragment item=" + BuiltInRegistries.ITEM.getOptional(fragment).orElse(null));
            ctx.check("the Stage 03 centrifuge and rod former keep transparent nodes 8300 and 8301", nodes,
                "d8300=" + d8300 + " d8301=" + d8301);

            var positiveControl = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            var freshFuel = NuclearContent.FUEL_ASSEMBLY.toStack();
            var markedSpent = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            markedSpent.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            int maxStackSize = positiveControl.getMaxStackSize();
            var fullSpent = positiveControl.copyWithCount(maxStackSize);
            var oversizeSpent = positiveControl.copy();
            oversizeSpent.setCount(maxStackSize + 1);
            var inputs = List.of(positiveControl, ItemStack.EMPTY, freshFuel, markedSpent, fullSpent, oversizeSpent);
            var before = inputs.stream().map(ItemStack::copy).toList();
            boolean wastePositive = NuclearWasteInputs.accepts(positiveControl) && NuclearWasteInputs.accepts(fullSpent);
            boolean wasteEmptyRejected = !NuclearWasteInputs.accepts(ItemStack.EMPTY);
            boolean wasteFuelRejected = !NuclearWasteInputs.accepts(freshFuel);
            boolean wasteMarkedRejected = !NuclearWasteInputs.accepts(markedSpent);
            boolean wasteOversizeRejected = !NuclearWasteInputs.accepts(oversizeSpent);
            boolean wasteInputsUnchanged = true;
            for (int i = 0; i < inputs.size(); i++) {
                wasteInputsUnchanged &= ItemStack.matches(inputs.get(i), before.get(i));
            }
            ctx.check("qwen waste-stack-predicate",
                wastePositive && wasteEmptyRejected && wasteFuelRejected && wasteMarkedRejected
                    && wasteOversizeRejected && wasteInputsUnchanged,
                "positive=" + wastePositive + " emptyRejected=" + wasteEmptyRejected
                    + " fuelRejected=" + wasteFuelRejected + " markedRejected=" + wasteMarkedRejected
                    + " oversizeRejected=" + wasteOversizeRejected + " inputsUnchanged=" + wasteInputsUnchanged);

            var wasteOps = ctx.level().registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var lockedStack = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            lockedStack.setCount(7);
            lockedStack.set(DataComponents.CUSTOM_NAME, Component.literal("qwen sealed locker sample"));
            lockedStack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("qwen locker lore"))));
            var locker = new NuclearWasteContents(lockedStack);
            lockedStack.setCount(1);
            lockedStack.remove(DataComponents.CUSTOM_NAME);
            boolean ownsCopy = locker.stack().getCount() == 7
                && Component.literal("qwen sealed locker sample").equals(locker.stack().get(DataComponents.CUSTOM_NAME));
            var savedLocker = (CompoundTag) NuclearWasteContents.CODEC.encodeStart(wasteOps, locker).getOrThrow();
            boolean schemaVersionOne = savedLocker.getInt("version").orElseThrow() == NuclearWasteContents.VERSION;
            boolean enclosedCount = savedLocker.getCompound("stack")
                .map(stackTag -> stackTag.get("count"))
                .map(countTag -> countTag instanceof IntTag count && count.value() == 7)
                .orElse(false);
            NuclearWasteContents reloaded = NuclearWasteContents.CODEC.parse(wasteOps, savedLocker).result().orElse(null);
            boolean reloadedCount = reloaded != null && reloaded.stack().getCount() == 7;
            boolean componentsRetained = reloaded != null
                && Component.literal("qwen sealed locker sample").equals(reloaded.stack().get(DataComponents.CUSTOM_NAME))
                && reloaded.stack().get(DataComponents.LORE) != null
                && List.of(Component.literal("qwen locker lore")).equals(reloaded.stack().get(DataComponents.LORE).lines());
            boolean copyMutationIsolated = false;
            if (reloaded != null) {
                var handedOut = reloaded.stack();
                handedOut.setCount(3);
                copyMutationIsolated = handedOut.getCount() == 3 && reloaded.stack().getCount() == 7;
            }

            var freshFuelControl = NuclearContent.FUEL_ASSEMBLY.toStack();
            freshFuelControl.setCount(3);
            freshFuelControl.set(DataComponents.CUSTOM_NAME, Component.literal("qwen fresh fuel control"));
            var freshFuelSchema = new CompoundTag();
            freshFuelSchema.putInt("version", NuclearWasteContents.VERSION);
            freshFuelSchema.put("stack", ItemStack.OPTIONAL_CODEC.encodeStart(wasteOps, freshFuelControl).getOrThrow());
            boolean freshFuelNeverAwarded = NuclearWasteContents.CODEC.parse(wasteOps, freshFuelSchema).isError();

            var forgedGradeControl = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            forgedGradeControl.setCount(5);
            forgedGradeControl.set(NuclearGrade.COMPONENT.get(), 2);
            var forgedGradeSchema = new CompoundTag();
            forgedGradeSchema.putInt("version", NuclearWasteContents.VERSION);
            forgedGradeSchema.put("stack", ItemStack.OPTIONAL_CODEC.encodeStart(wasteOps, forgedGradeControl).getOrThrow());
            boolean forgedGradeNeverAwarded = NuclearWasteContents.CODEC.parse(wasteOps, forgedGradeSchema).isError();

            ctx.check("qwen waste-storage-codec",
                ownsCopy && schemaVersionOne && enclosedCount && reloadedCount && componentsRetained
                    && copyMutationIsolated && freshFuelNeverAwarded && forgedGradeNeverAwarded,
                "ownsCopy=" + ownsCopy + " version=" + schemaVersionOne + " count=" + enclosedCount
                    + " reloadedCount=" + reloadedCount + " components=" + componentsRetained
                    + " copyIsolated=" + copyMutationIsolated + " freshFuelRejected=" + freshFuelNeverAwarded
                    + " forgedGradeRejected=" + forgedGradeNeverAwarded);
            ctx.check("the locker value owns its own copy of the stored stack", ownsCopy,
                "count=" + locker.stack().getCount());
            ctx.check("the waste storage schema is version 1 and preserves the enclosed count",
                schemaVersionOne && enclosedCount, "version=" + schemaVersionOne + " count=" + enclosedCount);
            ctx.check("decode preserves the enclosed count and unrelated components",
                reloadedCount && componentsRetained, "count=" + reloadedCount + " components=" + componentsRetained);
            ctx.check("mutating a handed-out copy leaves the locked value intact", copyMutationIsolated,
                "locked=" + (reloaded == null ? null : reloaded.stack().getCount()));
            ctx.check("a fresh fuel assembly is never awarded through the waste codec", freshFuelNeverAwarded, "");
            ctx.check("a spent assembly carrying a forged grade is never awarded", forgedGradeNeverAwarded, "");
            NuclearEquipmentFixtures.registrations(ctx);
            NuclearEquipmentFixtures.binAndTransactions(ctx);
            NuclearEquipmentFixtures.menu(ctx);
            NuclearEquipmentFixtures.locker(ctx, ctx.at(4, 1, 1));
        }

        @Override
        public void measure(TestContext ctx) {
        }
    }

    private static final class SupportRequired implements Fixture {
        @Override public String id() { return "nuclear_reactor_support_required"; }

        @Override
        public void build(TestContext ctx) {
            var origin = origin(ctx);
            var footprint = new NuclearReactorFootprint(origin, Direction.XN);
            var support = footprint.at(2, -1, 1);
            var supportState = ctx.level().getBlockState(support);
            ctx.check("far bottom corner starts on a sturdy non-origin support",
                !support.equals(origin.below()) && supportState.isFaceSturdy(ctx.level(), support, UP), supportState.toString());
            ctx.check("origin and every footprint cell start empty", footprint.cells().stream().allMatch(ctx.level()::isEmptyBlock), "");
            var kit = NuclearReactorContent.KIT.toStack();
            ctx.level().removeBlock(support, false);
            tryPlace(ctx, origin, 270, kit, false);
            ctx.check("qwen placement-missing-support",
                kit.getCount() == 1
                    && ctx.level().isEmptyBlock(origin) && ctx.level().getBlockEntity(origin) == null
                    && footprint.cells().stream().filter(p -> !p.equals(origin))
                        .allMatch(p -> ctx.level().isEmptyBlock(p) && ctx.level().getBlockEntity(p) == null), "");
            ctx.level().setBlockAndUpdate(support, supportState);
            tryPlace(ctx, origin, 270, kit, true);
            ctx.check("restored support accepts the same kit and consumes exactly one",
                kit.getCount() == 0 && owner(ctx, origin).footprint().front() == Direction.XN, "");
        }

        @Override
        public void measure(TestContext ctx) {
            var origin = origin(ctx);
            var footprint = new NuclearReactorFootprint(origin, Direction.XN);
            ctx.check("restored reactor forms on the full footprint", owner(ctx, origin).status().formed(), "");
            for (BlockPos cell : footprint.cells()) {
                if (!cell.equals(origin)) ctx.level().removeBlock(cell, false);
            }
            ctx.level().removeBlock(origin, false);
            ctx.check("cleanup clears every footprint cell", footprint.cells().stream().allMatch(ctx.level()::isEmptyBlock), "");
        }
    }

    private static final class Overlap implements Fixture {
        private NuclearReactorController firstOwner;
        private BlockPos second;
        private NuclearReactorFootprint secondFootprint;
        private ItemStack firstKit;
        private ItemStack secondKit;
        private int firstKitCount;

        @Override public String id() { return "nuclear_reactor_overlap"; }
        @Override public int ticks() { return 5; }

        @Override
        public void build(TestContext ctx) {
            var player = ctx.listener();
            var first = origin(ctx);
            firstKit = NuclearReactorContent.KIT.toStack();
            tryPlace(ctx, player, first, 270, firstKit, true);
            firstOwner = owner(ctx, first);
            firstKitCount = firstKit.getCount();

            // The second origin sits on clear supported ground three cells east of the first origin:
            // the origin cell and its support are outside the first housing, but a front-XP housing
            // extends two cells back toward -X, so its edge columns intersect the first housing.
            second = first.east(3);
            secondFootprint = new NuclearReactorFootprint(second, Direction.XP);
            ctx.check("the second origin is clear supported ground outside the first housing",
                ctx.level().isEmptyBlock(second)
                    && ctx.level().getBlockEntity(second) == null
                    && ctx.level().getBlockState(second.below()).isFaceSturdy(ctx.level(), second.below(), UP)
                    && !new NuclearReactorFootprint(first, Direction.XN).cells().contains(second), second.toString());
            secondKit = NuclearReactorContent.KIT.toStack();
            tryPlace(ctx, player, second, 90, secondKit, false);
            ctx.check("the rejected overlap preserves both kit counts exactly",
                firstKit.getCount() == firstKitCount && secondKit.getCount() == 1,
                "first " + firstKit.getCount() + ", second " + secondKit.getCount());
        }

        @Override
        public void measure(TestContext ctx) {
            var level = ctx.level();
            var firstCells = new java.util.HashSet<>(new NuclearReactorFootprint(origin(ctx), Direction.XN).cells());
            var shared = new java.util.HashSet<BlockPos>();
            for (BlockPos pos : secondFootprint.cells()) if (firstCells.contains(pos)) shared.add(pos);
            ctx.check("the second footprint really intersects the first housing", !shared.isEmpty(), shared.size() + " shared cells");
            ctx.check("every shared cell keeps the first reactor's identity",
                shared.stream().allMatch(pos -> firstIdentity(ctx, pos)), shared.size() + " cells");
            boolean untouched = secondFootprint.cells().stream()
                .filter(pos -> !shared.contains(pos))
                .allMatch(pos -> level.isEmptyBlock(pos) && level.getBlockEntity(pos) == null);
            ctx.check("the rejected placement leaves no second housing behind", untouched, "");
            ctx.check("the first reactor stays the available owner after the rejected overlap",
                NuclearReactorController.resolve(level, firstOwner.binding()) == firstOwner && firstOwner.status().available(),
                firstOwner.status().toString());
            ctx.check("qwen placement-overlapping-owner",
                firstKit.getCount() == firstKitCount && secondKit.getCount() == 1
                    && !shared.isEmpty()
                    && shared.stream().allMatch(pos -> firstIdentity(ctx, pos))
                    && secondFootprint.cells().stream()
                        .filter(pos -> !shared.contains(pos))
                        .allMatch(pos -> level.isEmptyBlock(pos) && level.getBlockEntity(pos) == null)
                    && NuclearReactorController.resolve(level, firstOwner.binding()) == firstOwner
                    && firstOwner.status().available(),
                "shared " + shared.size() + " cells, " + firstOwner.status());
        }

        private boolean firstIdentity(TestContext ctx, BlockPos pos) {
            var entity = ctx.level().getBlockEntity(pos);
            if (pos.equals(firstOwner.getBlockPos())) return entity == firstOwner;
            return entity instanceof NuclearReactorFragment fragment
                && firstOwner.binding().equals(fragment.binding());
        }
    }

    private static final class LiquidObstruction implements Fixture {
        @Override public String id() { return "nuclear_reactor_liquid_obstruction"; }

        @Override
        public void build(TestContext ctx) {
            var origin = origin(ctx);
            var footprint = new NuclearReactorFootprint(origin, Direction.XN);
            var water = footprint.at(0, 2, -1);
            var level = ctx.level();
            var kit = NuclearReactorContent.KIT.toStack();
            level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
            try {
                tryPlace(ctx, origin, 270, kit, false);
                ctx.check("qwen placement-fluid-obstruction",
                    kit.getCount() == 1 && level.getFluidState(water).isSource()
                        && footprint.cells().stream().allMatch(p -> level.getBlockEntity(p) == null
                            && (p.equals(water) || level.isEmptyBlock(p))),
                    "kit=" + kit.getCount() + ", water=" + level.getFluidState(water));
            } finally {
                level.setBlockAndUpdate(water, Blocks.AIR.defaultBlockState());
            }
            tryPlace(ctx, origin, 270, kit, true);
            ctx.check("the same footprint forms when its water obstruction is removed",
                kit.isEmpty() && owner(ctx, origin).footprint().front() == Direction.XN, "");
        }

        @Override
        public void measure(TestContext ctx) {
            ctx.level().removeBlock(origin(ctx), false);
        }
    }

    private static final class ForeignFragment implements Fixture {
        private NuclearReactorController reactor;
        private NuclearReactorBinding binding;
        private BlockPos foreignPos;
        private UUID forgedIdentity;

        @Override public String id() { return "nuclear_reactor_foreign_fragment"; }
        @Override public int ticks() { return 16; }

        @Override
        public void build(TestContext ctx) {
            tryPlace(ctx, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            binding = reactor.binding();
            foreignPos = reactor.footprint().at(2, 2, 1);
            forgedIdentity = UUID.randomUUID();
            ctx.after(2, () -> forgeAtSafeTick(ctx));
        }

        /**
         * A fragment re-checks its owner whenever (gameTime + its position) % 20 == 0 and drops a save whose owner
         * will not claim it. To prove the old controller left the forged cell untouched, forge only when that
         * self-check cannot run through the observation tick.
         */
        private void forgeAtSafeTick(TestContext ctx) {
            int phase = Math.floorMod(ctx.level().getGameTime() + foreignPos.asLong(), 20);
            if (phase == 0 || phase >= 17) {
                ctx.after(1, () -> forgeAtSafeTick(ctx));
                return;
            }
            var level = ctx.level();
            ctx.check("the placed reactor is available before the foreign fragment",
                reactor.status().formed() && reactor.status().available(), reactor.status().toString());
            var part = (NuclearReactorFragment) Objects.requireNonNull(level.getBlockEntity(foreignPos), "fragment at " + foreignPos);
            var saved = part.saveWithFullMetadata(level.registryAccess());
            var forged = new NuclearReactorBinding(binding.dimension(), binding.position(), forgedIdentity);
            NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, forged).result()
                .ifPresent(tag -> saved.put("binding", tag));
            var reloaded = reloadFragment(ctx, part, saved);
            ctx.check("the forged fragment reloaded in place keeps its block and the new binding",
                level.getBlockState(foreignPos).is(NuclearReactorContent.FRAGMENT.get())
                    && level.getBlockEntity(foreignPos) == reloaded && forged.equals(reloaded.binding()),
                level.getBlockState(foreignPos) + " " + reloaded.binding());
            ctx.after(2, () -> observe(ctx));
        }

        private void observe(TestContext ctx) {
            var level = ctx.level();
            var footprint = reactor.footprint();
            var status = reactor.status();
            boolean ownGone = ownReservationsGone(ctx, footprint);
            boolean portsGone = portsAbsent(ctx, footprint);
            boolean foreignKept = level.getBlockEntity(foreignPos) instanceof NuclearReactorFragment f
                && forgedIdentity.equals(f.binding().identity());
            ctx.check("qwen fragment-foreign-identity",
                level.getBlockEntity(footprint.origin()) == reactor && !status.available() && !status.formed()
                    && portsGone && ownGone && foreignKept, status.toString());
            ctx.check("the old reactor is unavailable after the foreign fragment",
                !status.available() && !status.formed(), status.toString());
            ctx.check("the old reactor's ports are absent", portsGone,
                "inlet " + FluidPlacement.portsAt(level, footprint.waterInlet().position())
                    + " outlet " + FluidPlacement.portsAt(level, footprint.steamOutlet().position()));
            ctx.check("the old controller erased only its own reservations", ownGone && foreignKept,
                "foreign cell: " + level.getBlockEntity(foreignPos));
        }

        @Override
        public void measure(TestContext ctx) {
            var status = reactor.status();
            ctx.check("the old reactor stays unavailable with its ports absent",
                !status.available() && !status.formed() && portsAbsent(ctx, reactor.footprint()), status.toString());
            ctx.check("the old controller keeps none of its own reservations",
                ownReservationsGone(ctx, reactor.footprint()), "");
        }

        private boolean ownReservationsGone(TestContext ctx, NuclearReactorFootprint footprint) {
            return footprint.cells().stream()
                .filter(p -> !p.equals(footprint.origin()) && !p.equals(foreignPos))
                .allMatch(p -> ctx.level().isEmptyBlock(p) && ctx.level().getBlockEntity(p) == null);
        }

        private boolean portsAbsent(TestContext ctx, NuclearReactorFootprint footprint) {
            return FluidPlacement.portsAt(ctx.level(), footprint.waterInlet().position()).isEmpty()
                && FluidPlacement.portsAt(ctx.level(), footprint.steamOutlet().position()).isEmpty();
        }
    }

    private static final class UnloadedLookup implements Fixture {
        private static final BlockPos PROBE = new BlockPos(1_041_600, 200, 1_041_610);
        private final ChunkPos chunk = new ChunkPos(PROBE.getX() >> 4, PROBE.getZ() >> 4);
        private NuclearReactorBinding binding;
        private NuclearReactorController resolved;
        private java.util.List<mods.eln.sim.fluid.FluidDevice.FluidPort> ports;

        @Override public String id() { return "nuclear_reactor_unloaded_lookup"; }

        @Override
        public void build(TestContext ctx) {
            var level = ctx.level();
            var source = level.getChunkSource();
            ctx.check("far probe chunk is unloaded before any lookup",
                source.getChunkNow(chunk.x(), chunk.z()) == null, "");
            binding = new NuclearReactorBinding(level.dimension().identifier(), PROBE, UUID.randomUUID());
            resolved = NuclearReactorController.resolve(level, binding);
            ports = FluidPlacement.portsAt(level, PROBE);
            ctx.check("qwen fragment-no-chunk-load",
                resolved == null && ports.isEmpty() && source.getChunkNow(chunk.x(), chunk.z()) == null,
                "resolved " + resolved + ", ports " + ports);
        }

        @Override
        public void measure(TestContext ctx) {
            var level = ctx.level();
            var source = level.getChunkSource();
            ctx.check("unloaded lookup stays unavailable and leaves no ticket behind",
                NuclearReactorController.resolve(level, binding) == null
                    && FluidPlacement.portsAt(level, PROBE).isEmpty()
                    && source.getChunkNow(chunk.x(), chunk.z()) == null, "");
        }
    }

    private static final class FragmentOrphanCleanup implements Fixture {

        @Override public String id() { return "nuclear_reactor_orphan_cleanup"; }
        @Override public int ticks() { return 60; }

        @Override
        public void build(TestContext ctx) {
            var level = ctx.level();
            BlockPos unbound = ctx.at(1, 1, 1);
            BlockPos bound = ctx.at(4, 1, 1);
            BlockPos bystander = ctx.at(5, 1, 1);
            BlockPos emptyOwner = ctx.at(7, 1, 1);

            // An unbound fragment, placed through its own native blockstate.
            level.setBlockAndUpdate(unbound, NuclearReactorContent.FRAGMENT.get().defaultBlockState());

            // A second fragment whose owner binding is persisted and points at a loaded but empty position.
            level.setBlockAndUpdate(bound, NuclearReactorContent.FRAGMENT.get().defaultBlockState());
            var binding = new NuclearReactorBinding(level.dimension().identifier(), emptyOwner, UUID.randomUUID());
            var part = (NuclearReactorFragment) Objects.requireNonNull(level.getBlockEntity(bound));
            var saved = part.saveWithFullMetadata(level.registryAccess());
            saved.put("binding", NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).getOrThrow());
            reloadFragment(ctx, part, saved);

            // An unrelated nearby block the cleanup must not touch.
            level.setBlockAndUpdate(bystander, Blocks.OBSIDIAN.defaultBlockState());

            ctx.check("unbound fragment keeps the native blockstate and no owner",
                level.getBlockState(unbound).is(NuclearReactorContent.FRAGMENT.get())
                    && level.getBlockEntity(unbound) instanceof NuclearReactorFragment unboundPart && unboundPart.binding() == null, "");
            ctx.check("bound fragment persists a binding to a loaded empty owner",
                level.getBlockState(bound).is(NuclearReactorContent.FRAGMENT.get())
                    && level.getBlockEntity(bound) instanceof NuclearReactorFragment boundPart && binding.equals(boundPart.binding())
                    && NuclearReactorController.isLoaded(level, emptyOwner) && level.isEmptyBlock(emptyOwner), "");
        }

        @Override
        public void measure(TestContext ctx) {
            var level = ctx.level();
            BlockPos unbound = ctx.at(1, 1, 1);
            BlockPos bound = ctx.at(4, 1, 1);
            BlockPos bystander = ctx.at(5, 1, 1);
            BlockPos emptyOwner = ctx.at(7, 1, 1);
            var removedBoth = level.isEmptyBlock(unbound) && level.getBlockEntity(unbound) == null
                && level.isEmptyBlock(bound) && level.getBlockEntity(bound) == null;
            var noItems = level.getEntitiesOfClass(ItemEntity.class, new AABB(bound).inflate(4)).isEmpty();
            var bystanderIntact = level.getBlockState(bystander).is(Blocks.OBSIDIAN);
            ctx.check("both orphan fragments are removed by their own tick", removedBoth, "");
            ctx.check("orphan cleanup produces no items", noItems, "");
            ctx.check("the unrelated nearby block is untouched", bystanderIntact, "");
            ctx.check("qwen fragment-orphan-cleanup",
                removedBoth && noItems && bystanderIntact && level.isEmptyBlock(emptyOwner), "");
        }
    }

    private static final class DedicatedItemPorts implements Fixture {
        private NuclearReactorController reactor;

        @Override public String id() { return "nuclear_reactor_sided_item_ports"; }

        @Override
        public void build(TestContext ctx) {
            tryPlace(ctx, origin(ctx), 180, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
        }

        @Override
        public void measure(TestContext ctx) {
            var level = ctx.level();
            var fuelPort = reactor.footprint().fuelInput();
            var wastePort = reactor.footprint().spentOutput();
            var side = fuelPort.outward().toEnumFacing();
            var input = Objects.requireNonNull(level.getCapability(Capabilities.Item.BLOCK, fuelPort.position(), side));
            var output = Objects.requireNonNull(level.getCapability(Capabilities.Item.BLOCK, wastePort.position(), side));
            var assembly = ItemResource.of(NuclearContent.FUEL_ASSEMBLY.toStack());
            var rod = ItemResource.of(NuclearContent.FUEL_ROD.toStack());
            var spent = ItemResource.of(NuclearReactorContent.SPENT_ASSEMBLY.toStack());
            try (var transaction = Transaction.openRoot()) {
                ctx.check("the faces each expose one dedicated slot and reject incorrect item placement",
                    input.size() == 1 && output.size() == 1 && input.insert(0, rod, 1, transaction) == 0
                        && output.insert(0, assembly, 1, transaction) == 0
                        && output.insert(0, spent, 1, transaction) == 0, "");
                ctx.check("assembly insertion uses the actual fuel slot", input.insert(0, assembly, 1, transaction) == 1, "");
            }
            ctx.check("aborted assembly insertion restores the shared inventory",
                reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty(), "");
            try (var transaction = Transaction.openRoot()) {
                ctx.check("a player or automation can pay one valid assembly into the fuel port",
                    input.insert(0, assembly, 1, transaction) == 1, "");
                transaction.commit();
            }
            try (var transaction = Transaction.openRoot()) {
                ctx.check("automation cannot extract the paid assembly from either face",
                    input.extract(0, assembly, 1, transaction) == 0 && output.extract(0, assembly, 1, transaction) == 0, "");
            }
            reactor.inventory().setItem(NuclearReactorInventory.SPENT, NuclearReactorContent.SPENT_ASSEMBLY.toStack());
            try (var transaction = Transaction.openRoot()) {
                ctx.check("only the waste face extracts a spent assembly",
                    input.extract(0, spent, 1, transaction) == 0 && output.extract(0, spent, 1, transaction) == 1, "");
                transaction.commit();
            }
            ctx.check("committed extraction updates the controller inventory exactly once",
                reactor.inventory().getItem(NuclearReactorInventory.SPENT).isEmpty(), "");
            level.removeBlock(fuelPort.position(), false);
            try (var transaction = Transaction.openRoot()) {
                ctx.check("removed or invalidated port handles cannot see or mutate the reactor inventory",
                    input.getResource(0).isEmpty() && output.getResource(0).isEmpty()
                        && input.insert(0, assembly, 1, transaction) == 0 && output.extract(0, spent, 1, transaction) == 0, "");
            }
            level.removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class AutomationGrades implements Fixture {
        private NuclearReactorController reactor;

        @Override public String id() { return "nuclear_reactor_automation_grades"; }

        @Override
        public void build(TestContext ctx) {
            tryPlace(ctx, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            ctx.after(3, () -> verifyAutomation(ctx));
        }

        private void verifyAutomation(TestContext ctx) {
            var pos = reactor.getBlockPos();
            var caps = new java.util.ArrayList<ResourceHandler<ItemResource>>();
            for (var side : net.minecraft.core.Direction.values()) {
                caps.add(Objects.requireNonNull(
                    ctx.level().getCapability(Capabilities.Item.BLOCK, pos, side),
                    "missing item capability on " + side));
            }
            ctx.check("all six faces expose the controller item capability", caps.size() == 6, caps.toString());

            var stripped = NuclearContent.FUEL_ASSEMBLY.toStack();
            stripped.remove(NuclearGrade.COMPONENT.get());
            var impostor = NuclearContent.FUEL_ROD.toStack();
            impostor.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
            var wrongRejected = caps.stream().allMatch(cap -> {
                try (var tx = Transaction.openRoot()) {
                    return cap.insert(0, ItemResource.of(stripped), 1, tx) == 0
                        && cap.insert(0, ItemResource.of(impostor), 1, tx) == 0;
                }
            });
            ctx.check("ungraded assembly and forged grade on another item are refused", wrongRejected
                && reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty()
                && reactor.inventory().getItem(NuclearReactorInventory.SPENT).isEmpty(),
                "stripped=" + stripped + ", impostor=" + impostor);

            var grades = new java.util.ArrayList<Boolean>();
            var gradeDetail = new StringBuilder();
            for (int grade = NuclearGrade.BASE; grade <= NuclearGrade.MAX; grade++) {
                var assembly = NuclearContent.FUEL_ASSEMBLY.toStack();
                assembly.set(NuclearGrade.COMPONENT.get(), grade);
                boolean allFaces = caps.stream().allMatch(cap -> {
                    try (var tx = Transaction.openRoot()) {
                        return cap.insert(0, ItemResource.of(assembly), 1, tx) == 1;
                    }
                });
                boolean committed;
                try (var tx = Transaction.openRoot()) {
                    committed = caps.get(0).insert(0, ItemResource.of(assembly), 1, tx) == 1;
                    tx.commit();
                }
                var inSlot = reactor.inventory().getItem(NuclearReactorInventory.FUEL);
                boolean stored = committed && inSlot.getCount() == 1
                    && ItemStack.isSameItemSameComponents(inSlot, assembly);
                grades.add(allFaces && stored);
                gradeDetail.append(grade).append('=').append(allFaces && stored).append(' ');
                reactor.inventory().setItem(NuclearReactorInventory.FUEL, ItemStack.EMPTY);
            }
            ctx.check("checked grades 1, 2 and 3 each enter the fuel slot, then the slot empties",
                grades.size() == 3 && grades.stream().allMatch(Boolean::booleanValue), gradeDetail.toString());

            var spent = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            var spentRefused = caps.stream().allMatch(cap -> {
                try (var tx = Transaction.openRoot()) {
                    return cap.insert(NuclearReactorInventory.FUEL, ItemResource.of(spent), 1, tx) == 0
                        && cap.insert(NuclearReactorInventory.SPENT, ItemResource.of(spent), 1, tx) == 0;
                }
            });
            ctx.check("spent assembly insertion is refused on every face", spentRefused
                && reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty()
                && reactor.inventory().getItem(NuclearReactorInventory.SPENT).isEmpty(), spent.toString());

            var loaded = NuclearContent.FUEL_ASSEMBLY.toStack();
            loaded.set(NuclearGrade.COMPONENT.get(), NuclearGrade.BASE);
            reactor.inventory().setItem(NuclearReactorInventory.FUEL, loaded);
            var extractRefused = caps.stream().allMatch(cap -> {
                try (var tx = Transaction.openRoot()) {
                    return cap.extract(0, ItemResource.of(loaded), 1, tx) == 0;
                }
            });
            var stillLoaded = reactor.inventory().getItem(NuclearReactorInventory.FUEL);
            ctx.check("fuel extraction is refused on every face and the assembly stays loaded", extractRefused
                && stillLoaded.getCount() == 1 && ItemStack.isSameItemSameComponents(stillLoaded, loaded),
                stillLoaded.toString());
            ctx.check("qwen inventory-wrong-component",
                wrongRejected && grades.size() == 3 && grades.stream().allMatch(Boolean::booleanValue)
                    && spentRefused && extractRefused && stillLoaded.getCount() == 1, gradeDetail.toString());
        }

        @Override
        public void measure(TestContext ctx) {
            reactor.inventory().clearContent();
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class AutomationRollback implements Fixture {
        private NuclearReactorController reactor;

        @Override public String id() { return "nuclear_reactor_automation_rollback"; }

        @Override
        public void build(TestContext ctx) {
            tryPlace(ctx, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            ctx.after(3, () -> {
                var item = ctx.level().getCapability(Capabilities.Item.BLOCK, reactor.getBlockPos(), UP);
                ctx.check("the controller exposes a live sided item capability", item != null, "");
                if (item == null) return;
                int accepted;
                try (var tx = Transaction.openRoot()) {
                    accepted = item.insert(NuclearReactorInventory.FUEL,
                        ItemResource.of(NuclearContent.FUEL_ASSEMBLY.toStack()), 1, tx);
                }
                ctx.check("qwen inventory-transaction-rollback",
                    accepted == 1
                        && reactor.inventory().getItem(NuclearReactorInventory.FUEL).isEmpty()
                        && reactor.status().state() == NuclearReactorState.OFF
                        && reactor.status().remainingWork() == 0,
                    "accepted " + accepted + ", fuel slot " + reactor.inventory().getItem(NuclearReactorInventory.FUEL) + ", " + reactor.status());
                try (var tx = Transaction.openRoot()) {
                    ctx.check("a committed probe accepts the same valid assembly",
                        item.insert(NuclearReactorInventory.FUEL, ItemResource.of(NuclearContent.FUEL_ASSEMBLY.toStack()), 1, tx) == 1, "");
                    tx.commit();
                }
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var fuel = reactor.inventory().getItem(NuclearReactorInventory.FUEL);
            ctx.check("commit lands one exact component-bearing assembly in slot 0",
                fuel.getCount() == 1
                    && fuel.is(NuclearContent.FUEL_ASSEMBLY.get())
                    && NuclearReactorInventory.fuelGrade(fuel) > 0
                    && ItemStack.isSameItemSameComponents(fuel, NuclearContent.FUEL_ASSEMBLY.toStack()),
                fuel.toString());
            ctx.check("committing the fuel starts no work on its own",
                reactor.status().state() == NuclearReactorState.OFF && reactor.status().remainingWork() == 0,
                reactor.status().toString());
            reactor.inventory().clearContent();
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class ControlAuthorization implements Fixture {
        private static final UUID OWNER_ID = UUID.nameUUIDFromBytes("eln-reactor-owner".getBytes());
        private static final UUID GAMEMASTER_ID = UUID.nameUUIDFromBytes("eln-reactor-gamemaster".getBytes());
        private static final UUID VIEWER_ID = UUID.nameUUIDFromBytes("eln-reactor-viewer".getBytes());

        private FakePlayer ownerPlayer;
        private FakePlayer gamemaster;
        private FakePlayer viewer;
        private NuclearReactorMenu ownerMenu;
        private NuclearReactorMenu gamemasterMenu;
        private NuclearReactorMenu viewerMenu;
        private NuclearReactorController reactor;
        private boolean ownerDryStop;
        private boolean ownerRateLimited;
        private boolean gamemasterCrossStop;
        private boolean viewerOwnToken;
        private boolean viewerOwnerToken;
        private boolean ownerSecondRound;
        private boolean viewerNeverAuthorized;

        @Override public String id() { return "nuclear_reactor_control_authorization"; }
        @Override public int ticks() { return 12; }

        @Override
        public void build(TestContext ctx) {
            ownerPlayer = new FakePlayer(ctx.level(), new GameProfile(OWNER_ID, "eln_reactor_owner"));
            gamemaster = new FakePlayer(ctx.level(), new GameProfile(GAMEMASTER_ID, "eln_reactor_gamemaster"));
            viewer = new FakePlayer(ctx.level(), new GameProfile(VIEWER_ID, "eln_reactor_viewer"));
            ctx.check("three isolated control players keep distinct identities",
                !ownerPlayer.getUUID().equals(gamemaster.getUUID())
                    && !ownerPlayer.getUUID().equals(viewer.getUUID())
                    && !gamemaster.getUUID().equals(viewer.getUUID()), "");
            tryPlace(ctx, ownerPlayer, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            ownerMenu = attachMenu(ctx, reactor, ownerPlayer);
            gamemasterMenu = attachSession(ctx, reactor, gamemaster);
            viewerMenu = attachSession(ctx, reactor, viewer);
            ctx.after(4, () -> {
                try {
                    opGamemaster(ctx, gamemaster);
                    ownerDryStop = !ownerPlayer.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                        && action(ownerPlayer, ownerMenu, 1) && reactor.status().state() == NuclearReactorState.OFF;
                    ctx.check("dry STOP by the owner is accepted and leaves the reactor off", ownerDryStop, reactor.status().toString());
                    ownerRateLimited = !action(ownerPlayer, ownerMenu, 1);
                    ctx.check("owner repeat in the same tick is rate limited", ownerRateLimited, "");
                    boolean gmPermission = gamemaster.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)
                        && !gamemaster.getUUID().equals(ownerPlayer.getUUID());
                    gamemasterCrossStop = gmPermission && action(gamemaster, gamemasterMenu, 1)
                        && reactor.status().state() == NuclearReactorState.OFF;
                    ctx.check("game-master cross-player STOP succeeds on the owner's rate tick",
                        gamemasterCrossStop, reactor.status().toString());
                    viewerOwnToken = !action(viewer, viewerMenu, 1);
                    ctx.check("viewer with a valid own token is rejected without ownership or game-master",
                        viewerOwnToken, reactor.status().toString());
                    viewer.containerMenu = ownerMenu;
                    boolean rejected = !NuclearReactorControls.handle(viewer,
                        new NuclearReactorControls.Request(ownerMenu.containerId, ownerMenu.session(), 1));
                    viewer.containerMenu = viewerMenu;
                    viewerOwnerToken = rejected;
                    ctx.check("viewer presenting the owner's otherwise-valid token is rejected", viewerOwnerToken, reactor.status().toString());
                } finally {
                    deop(ctx, gamemaster);
                }
            });
            ctx.after(8, () -> {
                try {
                    opGamemaster(ctx, gamemaster);
                    ownerSecondRound = action(ownerPlayer, ownerMenu, 1)
                        && reactor.status().state() == NuclearReactorState.OFF;
                    ctx.check("owner STOP succeeds once its rate window elapses", ownerSecondRound, reactor.status().toString());
                    viewerNeverAuthorized = !action(viewer, viewerMenu, 1);
                    ctx.check("viewer with no rate history is still refused, so refusal is authorization not rate",
                        viewerNeverAuthorized, reactor.status().toString());
                } finally {
                    deop(ctx, gamemaster);
                }
            });
        }

        @Override
        public void measure(TestContext ctx) {
            try {
                ctx.check("qwen control-player-authorization",
                    ownerDryStop && ownerRateLimited && gamemasterCrossStop && viewerOwnToken && viewerOwnerToken
                        && ownerSecondRound && viewerNeverAuthorized
                        && reactor.status().state() == NuclearReactorState.OFF
                        && reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount() == 0
                        && reactor.inventory().getItem(NuclearReactorInventory.SPENT).getCount() == 0, reactor.status().toString());
            } finally {
                ownerPlayer.containerMenu = ownerPlayer.inventoryMenu;
                gamemaster.containerMenu = gamemaster.inventoryMenu;
                viewer.containerMenu = viewer.inventoryMenu;
                deop(ctx, gamemaster);
                ctx.level().removeBlock(reactor.getBlockPos(), false);
            }
        }

        /** Attach a session menu without asserting authorization (a viewer must attach cleanly and be refused later). */
        private static NuclearReactorMenu attachSession(TestContext ctx, NuclearReactorController controller, ServerPlayer player) {
            var at = controller.getBlockPos();
            var near = at.relative(controller.footprint().front().toEnumFacing(), 2);
            player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
            var menu = new NuclearReactorMenu(23, player.getInventory(), controller, at, UUID.randomUUID(), NuclearReactorControls.LOCAL);
            player.containerMenu = menu;
            return menu;
        }

        private static void opGamemaster(TestContext ctx, ServerPlayer player) {
            ctx.level().getServer().getPlayerList().op(new NameAndId(player.getGameProfile()),
                Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
        }

        private static void deop(TestContext ctx, ServerPlayer player) {
            ctx.level().getServer().getPlayerList().deop(new NameAndId(player.getGameProfile()));
        }
    }

    private static final class ControlAccess implements Fixture {
        private ServerPlayer player;
        private NuclearReactorController reactor;
        private NuclearReactorMenu menu;
        private BlockPos access;
        private boolean witnessLive = true;
        private boolean withinLinkCap;
        private boolean initialActionPassed;
        private boolean refusedAfterWitnessInvalidation;
        private boolean refusedBeyondMenuCap;

        @Override public String id() { return "nuclear_reactor_control_access"; }
        @Override public int ticks() { return 22; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            var binding = reactor.binding();
            // A linked panel position: inside the 64-block link cap, far outside the 8-block menu cap.
            access = binding.position().west(40);
            var accessChunk = new ChunkPos(access.getX() >> 4, access.getZ() >> 4);
            ctx.level().getChunkSource().addTicketWithRadius(TicketType.FORCED, accessChunk, 0);
            // A full dedicated batch can still be generating this distant chunk when the ticket is queued.
            ctx.level().getChunk(accessChunk.x(), accessChunk.z());
            // A synthetic same-world witness: like a linked panel it rechecks live identity on every use.
            NuclearReactorControls.AccessPoint witness = (level, pos, target) ->
                level == ctx.level() && pos.equals(access) && target.equals(binding) && witnessLive;
            // The fake player stands right beside the panel.
            player.setPos(access.getX() + 0.5, access.getY(), access.getZ() + 0.5);
            menu = new NuclearReactorMenu(25, player.getInventory(), reactor, access, UUID.randomUUID(), witness);
            player.containerMenu = menu;
            ctx.after(4, () -> {
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack().copyWithCount(2));
                withinLinkCap = access.distSqr(binding.position()) <= NuclearReactorControls.MAX_LINK_DISTANCE * NuclearReactorControls.MAX_LINK_DISTANCE
                    && NuclearReactorControls.read(ctx.level(), access, binding).available();
                ctx.check("a linked target inside the link cap stays readable", withinLinkCap,
                    "distance-squared " + access.distSqr(binding.position()) + ", " + NuclearReactorControls.read(ctx.level(), access, binding));
                initialActionPassed = action(player, menu, 0) && reactor.status().state() == NuclearReactorState.RUNNING;
                ctx.check("the initial action passes through the same-world witness", initialActionPassed, reactor.status().toString());
            });
            ctx.after(10, () -> {
                witnessLive = false;
                refusedAfterWitnessInvalidation = !action(player, menu, 1) && reactor.status().state() == NuclearReactorState.RUNNING;
                ctx.check("a correct-token action is refused once the witness is invalidated",
                    refusedAfterWitnessInvalidation, reactor.status().toString());
            });
            ctx.after(16, () -> {
                witnessLive = true;
                player.setPos(access.getX() - 10.5, access.getY(), access.getZ() + 0.5);
                refusedBeyondMenuCap = !action(player, menu, 1) && reactor.status().state() == NuclearReactorState.RUNNING;
                ctx.check("a correct-token action is refused beyond the menu cap",
                    refusedBeyondMenuCap, reactor.status().toString());
            });
        }

        @Override
        public void measure(TestContext ctx) {
            ctx.check("qwen control-distance-and-witness", withinLinkCap && initialActionPassed
                && refusedAfterWitnessInvalidation && refusedBeyondMenuCap,
                "cap=" + withinLinkCap + ", initial=" + initialActionPassed
                    + ", witness-refused=" + refusedAfterWitnessInvalidation + ", menu-refused=" + refusedBeyondMenuCap);
            player.containerMenu = player.inventoryMenu;
            ctx.level().getChunkSource().removeTicketWithRadius(TicketType.FORCED, new ChunkPos(access.getX() >> 4, access.getZ() >> 4), 0);
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class ActionCodec implements Fixture {
        private ServerPlayer player;
        private NuclearReactorController reactor;

        @Override public String id() { return "nuclear_reactor_action_codec"; }
        @Override public int ticks() { return 12; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            ctx.check("the request codec round-trips varied window ids, sessions, START and STOP",
                roundTrips(ctx,
                    new NuclearReactorControls.Request(0, UUID.randomUUID(), NuclearReactorControls.Action.START.wireId()),
                    new NuclearReactorControls.Request(23, UUID.randomUUID(), NuclearReactorControls.Action.STOP.wireId()),
                    new NuclearReactorControls.Request(17, UUID.randomUUID(), NuclearReactorControls.Action.START.wireId()),
                    new NuclearReactorControls.Request(4095, UUID.randomUUID(), NuclearReactorControls.Action.STOP.wireId())), "");
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            ctx.after(4, () -> {
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(NuclearReactorInventory.FUEL, NuclearContent.FUEL_ASSEMBLY.toStack().copyWithCount(2));
                var menu = attachMenu(ctx, reactor, player);
                var before = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                int fuelBefore = reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount();
                var unknown = wire(ctx, menu.containerId, menu.session(), 2);
                ctx.check("qwen control-payload-codec",
                    unknown.action() == 2 && !NuclearReactorControls.handle(player, unknown)
                        && reactor.saveWithFullMetadata(ctx.level().registryAccess()).equals(before)
                        && NuclearReactorControls.handle(player, wire(ctx, menu.containerId, menu.session(), 0))
                        && reactor.status().state() == NuclearReactorState.RUNNING
                        && reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount() == fuelBefore - 1
                        && !NuclearReactorControls.handle(player, wire(ctx, menu.containerId, menu.session(), 1)),
                    reactor.status().toString());
            });
        }

        @Override
        public void measure(TestContext ctx) {
            player.containerMenu = player.inventoryMenu;
            reactor.inventory().clearContent();
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }

        private static boolean roundTrips(TestContext ctx, NuclearReactorControls.Request... requests) {
            for (var request : requests) {
                if (!wire(ctx, request.containerId(), request.session(), request.action()).equals(request)) return false;
            }
            return true;
        }

        private static NuclearReactorControls.Request wire(TestContext ctx, int window, UUID session, int action) {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), ctx.level().registryAccess());
            var request = new NuclearReactorControls.Request(window, session, action);
            try {
                NuclearReactorControls.Request.CODEC.encode(buffer, request);
                return NuclearReactorControls.Request.CODEC.decode(buffer);
            } finally {
                buffer.release();
            }
        }
    }

    private static final class WaterFace implements Fixture {
        private NuclearReactorController reactor;
        private ServerPlayer player;
        private double baselineWater;
        private int waterBucketsHeld;
        private int emptyBucketsHeld;
        private InteractionResult ordinaryResult;
        private InteractionResult flangeResult;
        private InteractionResult wrongFaceResult;
        private InteractionResult intakeResult;

        @Override public String id() { return "nuclear_reactor_water_face"; }
        @Override public int ticks() { return 24; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 90, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            var binding = reactor.binding();
            var forged = new NuclearReactorBinding(binding.dimension(), binding.position(), UUID.randomUUID());
            ctx.check("the reactor forms under its own identity and another identity cannot address it",
                binding.identity() != null
                    && NuclearReactorController.resolve(ctx.level(), binding) == reactor
                    && NuclearReactorController.resolve(ctx.level(), forged) != reactor, binding.toString());
            ctx.after(4, () -> {
                var footprint = reactor.footprint();
                var inletPos = footprint.waterInlet().position();
                var intakeFace = footprint.waterInlet().outward().toEnumFacing();
                var flangePos = footprint.steamOutlet().position();
                var flangeFace = footprint.steamOutlet().outward().toEnumFacing();
                var ordinaryPos = footprint.cells().stream()
                    .filter(p -> !p.equals(footprint.origin()) && !p.equals(inletPos) && !p.equals(flangePos))
                    .findFirst().orElseThrow();
                var wrongFace = UP;
                player.setPos(inletPos.getX() + 0.5, inletPos.getY() + 0.5, inletPos.getZ() + 0.5);
                baselineWater = publicWater(ctx);
                ctx.check("nothing is delivered before any bucket is spent", baselineWater == 0.0,
                    "baseline=" + baselineWater + " " + reactor.status());
                ordinaryResult = bucketAttempt(ctx, ordinaryPos, net.minecraft.core.Direction.UP);
                flangeResult = bucketAttempt(ctx, flangePos, flangeFace);
                wrongFaceResult = bucketAttempt(ctx, inletPos, wrongFace);
                intakeResult = bucketAttempt(ctx, inletPos, intakeFace);
                ctx.check("an ordinary fragment refuses the water bucket", ordinaryResult == InteractionResult.PASS
                    && waterBucketsHeld >= 1, ordinaryResult + " held=" + waterBucketsHeld + " empty=" + emptyBucketsHeld);
                ctx.check("the steam flange refuses the water bucket even on its outward face",
                    flangeResult == InteractionResult.PASS, flangeResult + " held=" + waterBucketsHeld + " empty=" + emptyBucketsHeld);
                ctx.check("a wrong face of the inlet fragment refuses the water bucket",
                    wrongFaceResult == InteractionResult.PASS && waterBucketsHeld == 3,
                    wrongFaceResult + " held=" + waterBucketsHeld + " empty=" + emptyBucketsHeld);
                ctx.check("only the rotated intake face spends the bucket",
                    intakeResult == InteractionResult.SUCCESS && emptyBucketsHeld == 1 && waterBucketsHeld == 3,
                    intakeResult + " held=" + waterBucketsHeld + " empty=" + emptyBucketsHeld);
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var later = publicWater(ctx);
            double delivered = later - baselineWater;
            // Public water is a liquid fraction, while the persisted native vessel holds liquid plus vapour mass.
            double oneBucket = 1000 * EaUnits.KG_PER_MB_WATER;
            var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("reactor_vessel");
            var vessel = FluidSaves.get(saved, "vessel");
            boolean oneBucketStored = vessel != null && Math.abs(vessel.water() - oneBucket) < 1e-9;
            boolean publishedRise = baselineWater == 0.0 && delivered > 0.0;
            ctx.check("one bucket is booked in the vessel and raises the later public water fraction",
                oneBucketStored && publishedRise,
                "baseline=" + baselineWater + " later=" + later + " delivered=" + delivered + " " + reactor.status());
            ctx.check("qwen port-wrong-face-bucket",
                intakeResult == InteractionResult.SUCCESS
                    && ordinaryResult == InteractionResult.PASS
                    && flangeResult == InteractionResult.PASS
                    && wrongFaceResult == InteractionResult.PASS
                    && waterBucketsHeld == 3 && emptyBucketsHeld == 1
                    && oneBucketStored && publishedRise,
                "intake=" + intakeResult + " ordinary=" + ordinaryResult + " flange=" + flangeResult
                    + " wrongFace=" + wrongFaceResult + " held=" + waterBucketsHeld + " empty=" + emptyBucketsHeld
                    + " baseline=" + baselineWater + " delivered=" + delivered);
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }

        private InteractionResult bucketAttempt(TestContext ctx, BlockPos pos, net.minecraft.core.Direction face) {
            var p = player;
            p.setItemInHand(HAND, new ItemStack(Items.WATER_BUCKET));
            var hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(face, 0.5), face, pos, false);
            var result = ctx.level().getBlockState(pos).useItemOn(p.getItemInHand(HAND), ctx.level(), p, HAND, hit);
            var hand = p.getItemInHand(HAND);
            if (hand.is(Items.WATER_BUCKET)) waterBucketsHeld++;
            else if (hand.is(Items.BUCKET)) emptyBucketsHeld++;
            p.setItemInHand(HAND, ItemStack.EMPTY);
            return result;
        }

        private double publicWater(TestContext ctx) {
            var wire = reactor.getUpdateTag(ctx.level().registryAccess());
            return NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, wire.get("status")).result()
                .map(NuclearReactorStatus::water)
                .orElseThrow(() -> new IllegalStateException("no public status on " + reactor.getBlockPos()));
        }
    }

    private static final class UnprimedNativeFeed implements Fixture {
        private NuclearReactorController reactor;
        private SubmersiblePumpElement pump;

        @Override public String id() { return "nuclear_reactor_unprimed_native_pump_fill"; }
        @Override public int ticks() { return 900; }

        @Override
        public void build(TestContext ctx) {
            var player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            var intake = reactor.footprint().waterInlet();
            var face = intake.outward().toEnumFacing();
            var intakeHit = Vec3.atCenterOf(intake.position()).relative(face, 0.5);
            var pumpPos = intake.position().relative(face).east();
            var layout = new Wp10aCases.Layout(ctx, width());
            pump = PipeCases.pumpInWater(ctx, layout, 6, 1);
            ctx.check("pump is installed on the intended feed line", pump.coordonate().pos().equals(pumpPos), pumpPos.toString());
            layout.used.add(intake.position().relative(face));
            layout.feed(pumpPos, pump.front.left());

            ctx.after(4, () -> {
                ctx.check("new reactor starts genuinely empty", reactor.status().water() == 0, reactor.status().toString());
                var kit = mods.eln.node.voxel.PipeKitItem.kitVoxels(1, 16 * 24);
                var material = mods.eln.node.voxel.KitSupply.of(kit);
                try {
                    ctx.kitClick(player, material, pumpPos, UP, Vec3.atCenterOf(pumpPos).relative(UP, 0.5), false);
                    ctx.kitClick(player, material, intake.position(), face, intakeHit, false);
                    boolean routed = !mods.eln.node.voxel.PipePlacer.active(player.getUUID());
                    var partners = FluidPlacement.partners(ctx.level(), reactor.fluidPorts().getFirst());
                    ctx.check("native pipe kit clicks terminate on the rotated intake and couple to it", routed && !partners.isEmpty(), partners.toString());
                } finally {
                    mods.eln.node.voxel.RoutePlacer.forget(player.getUUID());
                }
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var status = reactor.status();
            ctx.check("the installed pump raises the initially dry reactor above the grade-one start threshold",
                pump.submerged && pump.motor.getP() > 50 && status.water() >= 0.15,
                status + " pump=" + pump.getWaila());
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class NativeWaterFilter implements Fixture {
        private ServerPlayer player;
        private NuclearReactorController reactor;
        private PipePart feed;
        private double introducedWater;
        private int foreign;
        private double foreignKilograms;

        @Override public String id() { return "nuclear_reactor_native_water_filter"; }
        @Override public int ticks() { return 400; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            tryPlace(ctx, player, origin(ctx), 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, origin(ctx));
            var footprint = reactor.footprint();
            var water = footprint.waterInlet();
            var feedPos = water.position().relative(water.outward().toEnumFacing());
            // A large pipe holds this water charge and the foreign liquid below capacity.
            PipeCases.lay(ctx, feedPos, 2, 8, 8, 0, 8, 8, 16);
            feed = pipe(ctx, feedPos);
            ctx.after(4, () -> {
                var node = FluidWorld.nodeFor(feed.fluid);
                node.fill(0.5, 3e5, Water.T_AMBIENT);
                introducedWater = node.mass(SpeciesRegistry.WATER);
                var reg = SpeciesRegistry.get();
                foreign = reg.id("eln:diesel");
                foreignKilograms = 0.25 * node.volume * reg.byId(foreign).rhoL;
                ctx.check("the mixed charge leaves room for a gas cap",
                    introducedWater / Water.RHO_L + foreignKilograms / reg.byId(foreign).rhoL < 0.9 * node.volume, "");
                ctx.check("the feed pipe couples to the reactor's intake",
                    !FluidPlacement.partners(ctx.level(), reactor.fluidPorts().getFirst()).isEmpty(), "");
                EaUnits.add(node, foreign, foreignKilograms, Water.T_AMBIENT, false);
                ctx.check("the feed pipe holds the measured water beside a registered foreign species",
                    introducedWater > 0 && node.mass(foreign) > 0, String.format("%.4f kg water, %.4f kg %s",
                        introducedWater, node.mass(foreign), reg.byId(foreign).key));
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var vesselTag = reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("reactor_vessel");
            var vessel = FluidSaves.get(vesselTag, "vessel");
            var feedStub = FluidSaves.get(vesselTag, "feed");
            var dome = FluidSaves.get(vesselTag, "dome");
            var feedNode = FluidWorld.nodeFor(feed.fluid);
            double vesselWater = vessel == null ? 0 : vessel.water();
            double aggregate = vesselWater
                + (feedStub == null ? 0 : feedStub.water())
                + (dome == null ? 0 : dome.water())
                + feedNode.mWater;
            boolean foreignFree = vessel != null && (vessel.extra() == null
                || java.util.Arrays.stream(vessel.extra()).allMatch(m -> m == 0));
            boolean conserved = Math.abs(aggregate - introducedWater) < 1e-3 * introducedWater;
            ctx.check("the reactor vessel received water drawn in through the native pipe", vesselWater > 0,
                String.format("%.4f kg, %s", vesselWater, reactor.status()));
            ctx.check("the native vessel save has no foreign species mass", foreignFree, String.valueOf(vessel));
            ctx.check("aggregate water is conserved within the fixture solver tolerance", conserved,
                String.format("%.4f of %.4f kg", aggregate, introducedWater));
            ctx.check("qwen port-native-water-transfer", vesselWater > 0 && foreignFree && conserved,
                String.format("vessel %.4f of %.4f kg, stub %.4f kg, dome %.4f kg, foreign %s, %.4f kg",
                    vesselWater, introducedWater, feedStub == null ? 0 : feedStub.water(),
                    dome == null ? 0 : dome.water(), vessel == null ? "absent" : String.valueOf(vessel.extra()), foreignKilograms));
            ctx.line(String.format("mixed feed network progress: %.2f s longest stall, %.2f s dropped",
                feedNode.longestStall, feedNode.droppedTime));
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static final class HazardAdapter implements Fixture {
        private static final NuclearHazardSettings ENABLED = new NuclearHazardSettings(true, true, 20, 100, 4);
        private static final NuclearHazardSettings MARKERS_DISABLED = new NuclearHazardSettings(true, false, 20, 100, 4);
        private ServerPlayer player;
        private NuclearReactorController reactor;
        private NuclearReactorBinding binding;

        @Override public String id() { return "nuclear_hazard_adapter"; }

        @Override
        public void build(TestContext ctx) {
            player = ctx.listener();
            var pos = origin(ctx);
            tryPlace(ctx, player, pos, 270, NuclearReactorContent.KIT.toStack(), true);
            reactor = owner(ctx, pos);
            binding = reactor.binding();
            ctx.after(4, () -> {
                var world = ctx.level();
                var disabled = NuclearHazards.reading(world, pos, NuclearHazardSettings.DEFAULT);
                var cold = NuclearHazards.reading(world, pos, ENABLED);
                ctx.check("cold housing reads zero, and disabled sampling reports unavailable",
                    cold.available() && cold.points() == 0 && !disabled.available() && disabled.points() == 0, "");
                NuclearHazardFixtures.language(ctx, cold, disabled);
                var zeroText = NuclearDosimeterText.reading(cold);
                ctx.check("qwen dosimeter-message",
                    zeroText.getContents() instanceof TranslatableContents t
                        && "message.eln.nuclear_dosimeter.points".equals(t.getKey())
                        && Arrays.equals(t.getArgs(), new Object[]{0}),
                    String.valueOf(zeroText));
                var positiveText = NuclearDosimeterText.reading(new NuclearDetectorReading(4L, true, 47));
                ctx.check("positive dosimeter reading carries its bounded points argument",
                    positiveText.getContents() instanceof TranslatableContents t
                        && "message.eln.nuclear_dosimeter.points".equals(t.getKey())
                        && Arrays.equals(t.getArgs(), new Object[]{47}),
                    String.valueOf(positiveText));
                var unavailableText = NuclearDosimeterText.reading(disabled);
                ctx.check("unavailable dosimeter reading uses the dedicated argument-free key",
                    unavailableText.getContents() instanceof TranslatableContents t
                        && "message.eln.nuclear_dosimeter.unavailable".equals(t.getKey())
                        && t.getArgs().length == 0,
                    String.valueOf(unavailableText));
                ctx.check("marker creation refuses a healthy loaded controller",
                    !NuclearHazards.recordFailure(world, binding, ENABLED), "");
                for (int i = 0; i < 12; i++) fillBucket(ctx, reactor);
                reactor.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack());
                ctx.check("native Start enters running before exposure is sampled",
                    action(player, attachMenu(ctx, reactor, player), 0), reactor.status().toString());
            });
            ctx.after(9, () -> {
                var world = ctx.level();
                var local = NuclearHazards.reading(world, player.blockPosition(), ENABLED);
                ctx.check("detector uses the live loaded source and Manhattan distance without changing exposure",
                    local.available() && local.points() == 4 && player.getData(NuclearHazards.EXPOSURE).points() == 0,
                    local.toString());
                NuclearHazardFixtures.framing(ctx, player, local);
                NuclearHazardFixtures.nativeDosimeter(ctx, player);
                NuclearHazardFixtures.gameModes(ctx, player.position(), local.points(), ENABLED);
                NuclearHazardFixtures.vest(ctx, player.position(), local.points(), ENABLED);
                NuclearHazardFixtures.bounds(ctx, pos, ENABLED);
                var token = Items.CLOCK.getDefaultInstance();
                var listener = (ListeningPlayer) player;
                var firstBars = listener.actionBar.size();
                var first = NuclearDosimeterItem.sample(player, token, ENABLED);
                var firstBar = listener.lastActionBar();
                ctx.check("qwen dosimeter-server-use",
                    first == InteractionResult.SUCCESS
                        && NuclearDosimeterText.reading(local).getString().equals(firstBar)
                        && listener.actionBar.size() == firstBars + 1
                        && player.getCooldowns().isOnCooldown(token)
                        && player.getData(NuclearHazards.EXPOSURE).points() == 0,
                    "result=" + first + ", bar=" + firstBar + ", exposure=" + player.getData(NuclearHazards.EXPOSURE).points());
                var second = NuclearDosimeterItem.sample(player, token, ENABLED);
                ctx.check("a repeated dosimeter use inside the native cooldown is gated and does not re-report",
                    second == InteractionResult.PASS
                        && listener.actionBar.size() == firstBars + 1
                        && player.getCooldowns().isOnCooldown(token)
                        && player.getData(NuclearHazards.EXPOSURE).points() == 0,
                    "result=" + second + ", bars=" + listener.actionBar.size() + ", exposure=" + player.getData(NuclearHazards.EXPOSURE).points());
                var probe = Items.COMPASS.getDefaultInstance();
                var disabled = NuclearDosimeterItem.sample(player, probe, new NuclearHazardSettings(false, false, 20, 100, 4));
                ctx.check("a dosimeter use while the adapter is disabled reports unavailable and still cools down",
                    disabled == InteractionResult.SUCCESS
                        && NuclearDosimeterText.reading(new NuclearDetectorReading(0, false, 0)).getString().equals(listener.lastActionBar())
                        && player.getCooldowns().isOnCooldown(probe)
                        && player.getData(NuclearHazards.EXPOSURE).points() == 0,
                    "result=" + disabled + ", bar=" + listener.lastActionBar() + ", exposure=" + player.getData(NuclearHazards.EXPOSURE).points());
                player.getInventory().setItem(0, NuclearContent.FUEL_ROD.toStack());
                NuclearHazards.applySample(player, ENABLED);
                int points = player.getData(NuclearHazards.EXPOSURE).points();
                ctx.check("server sampling adds the ambient and exact carried-stack contributions",
                    points == 6, "exposure points=" + points + ", mode=" + player.gameMode());
                NuclearHazardFixtures.playerSave(ctx, player);
                ctx.check("physical owner controls can still stop with hazards available",
                    action(player, (NuclearReactorMenu) player.containerMenu, 1), reactor.status().toString());
                player.containerMenu = player.inventoryMenu;
            });
            ctx.after(14, () -> {
                var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                var work = saved.getCompound("nuclear").orElseThrow();
                work.putInt("damage", NuclearReactorWork.MAX_DAMAGE - 1);
                work.putInt("residual_work", 1);
                work.putString("state", NuclearReactorState.COOLDOWN.name());
                // The normal dry cooldown tick will latch the failure after native restore.
                saved.remove("reactor_vessel");
                reactor = restore(ctx, reactor, saved);
            });
        }

        @Override
        public void measure(TestContext ctx) {
            var world = ctx.level();
            ctx.check("a loaded failed reactor respects the marker creation switch",
                reactor.status().state() == NuclearReactorState.FAILED
                    && !NuclearHazards.recordFailure(world, binding, MARKERS_DISABLED), reactor.status().toString());
            var configured = mods.eln.ElnConfig.nuclearHazards();
            var before = world.getDataStorage().get(NuclearHazardData.TYPE);
            boolean autoRecorded = before != null && before.receipt(binding.identity()) != null;
            ctx.check("the native dry cooldown transition records a marker only when both switches allow it",
                autoRecorded == (configured.enabled() && configured.failureMarkers()), configured.toString());
            boolean created = NuclearHazards.recordFailure(world, binding, ENABLED);
            ctx.check("one failed identity adds exactly one marker",
                created != autoRecorded && !NuclearHazards.recordFailure(world, binding, ENABLED), "");
            var data = world.getDataStorage().get(NuclearHazardData.TYPE);
            var encoded = NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
            var decoded = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
            var active = NuclearHazards.reading(world, origin(ctx), MARKERS_DISABLED);
            ctx.check("the marker and first receipt persist together even when new markers are disabled",
                active.available() && active.points() == 24
                    && Objects.equals(data.receipt(binding.identity()), decoded.receipt(binding.identity()))
                    && data.receipt(binding.identity()) != null
                    && decoded.sample(world, origin(ctx), ENABLED) == active.points(), active.toString());
            var absent = new BlockPos(1_091_113, 100, 1_091_113);
            ctx.check("a detector lookup leaves an unrelated unloaded chunk absent",
                !NuclearReactorController.isLoaded(world, absent)
                    && !NuclearHazards.reading(world, absent, ENABLED).available()
                    && !NuclearReactorController.isLoaded(world, absent), "");
            NuclearHazardFixtures.markers(ctx, origin(ctx), binding, data, ENABLED);
            ctx.level().removeBlock(reactor.getBlockPos(), false);
        }
    }

    private static NuclearReactorFragment reloadFragment(TestContext ctx, NuclearReactorFragment prior, CompoundTag saved) {
        var world = ctx.level();
        var pos = prior.getBlockPos();
        world.removeBlockEntity(pos);
        var fresh = BlockEntity.loadStatic(pos, world.getBlockState(pos), saved, world.registryAccess());
        world.setBlockEntity(Objects.requireNonNull(fresh));
        return (NuclearReactorFragment) fresh;
    }

    private static NuclearReactorController restore(TestContext ctx, NuclearReactorController prior, CompoundTag saved) {
        var world = ctx.level();
        var pos = prior.getBlockPos();
        world.removeBlockEntity(pos);
        var fresh = BlockEntity.loadStatic(pos, world.getBlockState(pos), saved, world.registryAccess());
        world.setBlockEntity(Objects.requireNonNull(fresh));
        return (NuclearReactorController) fresh;
    }

    private static PipePart pipe(TestContext ctx, BlockPos pos) {
        return (PipePart) ctx.voxelByEntity(pos).parts.stream().filter(PipePart.class::isInstance).findFirst().orElseThrow();
    }

    private static NuclearReactorController owner(TestContext ctx, BlockPos pos) {
        return (NuclearReactorController) Objects.requireNonNull(ctx.level().getBlockEntity(pos), "missing reactor at " + pos);
    }

    private static void tryPlace(TestContext ctx, BlockPos origin, float yaw, ItemStack stack, boolean expected) {
        tryPlace(ctx, ctx.player(), origin, yaw, stack, expected);
    }

    private static void tryPlace(TestContext ctx, ServerPlayer player, BlockPos origin, float yaw, ItemStack stack, boolean expected) {
        float old = player.getYRot();
        var oldHand = player.getItemInHand(HAND);
        player.setYRot(yaw);
        player.setItemInHand(HAND, stack);
        try {
            var support = origin.below();
            var hit = new BlockHitResult(Vec3.atCenterOf(support).relative(UP, 0.5), UP, support, false);
            boolean placed = stack.useOn(new UseOnContext(player, HAND, hit)).consumesAction();
            ctx.check(expected ? "kit placement succeeds" : "kit placement rejects obstruction", placed == expected, "");
        } finally {
            player.setItemInHand(HAND, oldHand);
            player.setYRot(old);
        }
    }

    private static void fillBucket(TestContext ctx, NuclearReactorController controller) {
        var port = controller.footprint().waterInlet();
        var face = port.outward().toEnumFacing();
        var hit = new BlockHitResult(Vec3.atCenterOf(port.position()).relative(face, 0.5), face, port.position(), false);
        var result = ctx.holding(new ItemStack(Items.WATER_BUCKET), p ->
            ctx.level().getBlockState(port.position()).useItemOn(p.getItemInHand(HAND), ctx.level(), p, HAND, hit));
        if (result != InteractionResult.SUCCESS) throw new IllegalStateException("water inlet rejected bucket at " + port);
    }

    private static NuclearReactorMenu attachMenu(TestContext ctx, NuclearReactorController controller, ServerPlayer player) {
        var at = controller.getBlockPos();
        var near = at.relative(controller.footprint().front().toEnumFacing(), 2);
        player.setPos(near.getX() + 0.5, near.getY(), near.getZ() + 0.5);
        var menu = new NuclearReactorMenu(23, player.getInventory(), controller, at, UUID.randomUUID(), NuclearReactorControls.LOCAL);
        player.containerMenu = menu;
        ctx.check("local menu session is valid at the controller", menu.stillValid(player), "");
        return menu;
    }

    private static boolean action(ServerPlayer player, NuclearReactorMenu menu, int action) {
        return NuclearReactorControls.handle(player, new NuclearReactorControls.Request(menu.containerId, menu.session(), action));
    }
}
