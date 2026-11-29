package mods.eln.gametest.cases;

import mods.eln.fluid.FluidPlacement;
import mods.eln.fluid.FluidWorld;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.misc.Direction;
import mods.eln.node.voxel.PipePart;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.NuclearReactorContent;
import mods.eln.nuclear.NuclearReactorController;
import mods.eln.nuclear.NuclearReactorControls;
import mods.eln.nuclear.NuclearReactorFootprint;
import mods.eln.nuclear.NuclearReactorFragment;
import mods.eln.nuclear.NuclearReactorInventory;
import mods.eln.nuclear.NuclearReactorMenu;
import mods.eln.nuclear.NuclearReactorState;
import mods.eln.sim.fluid.Water;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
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
        cases.add(new Reload());
        cases.add(new ProtectedPlacement());
        cases.add(new SpentBackpressure());
        cases.add(new ChunkEviction());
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
            checkPort(ctx, footprint.waterInlet());
            checkPort(ctx, footprint.steamOutlet());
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
                && ports.getFirst().face() == location.outward().toEnumFacing().get3DDataValue(), ports.toString());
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
                status.remainingWork() > 0 && status.remainingWork() < 2400 && status.shellKelvin() > Water.TB
                    && status.water() > 0.405, status.toString());
            ctx.check("stop publishes cooldown without spending the queued item", action(player, menu, 1)
                && reactor.status().state() == NuclearReactorState.COOLDOWN
                && reactor.inventory().getItem(NuclearReactorInventory.FUEL).getCount() == 1, reactor.status().toString());
            player.containerMenu = player.inventoryMenu;
            ctx.level().removeBlock(reactor.getBlockPos(), false);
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
                ctx.check("live work and residual save beside the controller UUID", remaining > 0 && remaining < 2400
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
                var snapshot = mods.eln.nuclear.NuclearReactorStatus.CODEC.parse(NbtOps.INSTANCE, wire.get("status")).result().orElse(null);
                ctx.check("public update carries status and has no private save or inventory content",
                    wire.keySet().equals(java.util.Set.of("status")) && status.equals(snapshot), wire.toString());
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
        private NuclearReactorBinding binding;
        private int savedWork;

        @Override public String id() { return "nuclear_reactor_chunk_eviction"; }
        @Override public int ticks() { return 285; }

        @Override
        public void build(TestContext ctx) {
            tickets(ctx, true);
            for (BlockPos pos : footprint.cells()) {
                if (pos.getY() == ORIGIN.getY()) ctx.floor(pos.below());
            }
            var player = ctx.listener();
            tryPlace(ctx, player, ORIGIN, 270, NuclearReactorContent.KIT.toStack(), true);
            prior = owner(ctx, ORIGIN);
            binding = prior.binding();
            ctx.after(30, () -> {
                var menu = attachMenu(ctx, prior, player);
                for (int i = 0; i < 12; i++) fillBucket(ctx, prior);
                prior.inventory().setItem(0, NuclearContent.FUEL_ASSEMBLY.toStack());
                ctx.check("cross-chunk housing starts while both chunks are loaded", !left.equals(right) && action(player, menu, 0), "");
            });
            ctx.after(65, () -> {
                player.containerMenu = player.inventoryMenu;
                tickets(ctx, false);
            });
            ctx.after(220, () -> {
                var chunks = ctx.level().getChunkSource();
                ctx.check("both housing chunks really evict and passive lookup keeps them unloaded", prior.isRemoved()
                    && chunks.getChunkNow(left.x(), left.z()) == null && chunks.getChunkNow(right.x(), right.z()) == null
                    && NuclearReactorController.resolve(ctx.level(), binding) == null
                    && chunks.getChunkNow(left.x(), left.z()) == null && chunks.getChunkNow(right.x(), right.z()) == null, "");
                savedWork = prior.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear")
                    .getCompoundOrEmpty("active_charge").getIntOr("remaining_work", 0);
                tickets(ctx, true);
                ctx.level().getChunk(left.x(), left.z());
                ctx.level().getChunk(right.x(), right.z());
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
            } finally {
                ctx.level().removeBlock(ORIGIN, false);
                for (BlockPos pos : footprint.cells()) {
                    if (pos.getY() == ORIGIN.getY()) ctx.level().removeBlock(pos.below(), false);
                }
                tickets(ctx, false);
            }
        }

        private void tickets(TestContext ctx, boolean add) {
            var chunks = ctx.level().getChunkSource();
            for (ChunkPos chunk : List.of(left, right)) {
                if (add) chunks.addTicketWithRadius(TicketType.FORCED, chunk, 2);
                else chunks.removeTicketWithRadius(TicketType.FORCED, chunk, 2);
            }
        }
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
