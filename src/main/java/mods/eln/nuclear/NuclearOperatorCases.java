package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.gametest.TestCase;
import mods.eln.gametest.TestContext;
import mods.eln.gametest.cases.Ids;
import mods.eln.misc.Direction;
import mods.eln.nuclear.layout.BoardLayout.Control;
import mods.eln.sixnode.electricalredstoneinput.ElectricalRedstoneInputElement;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** GameTests using the same placement, ray selection and menu commands as the installed board. */
public final class NuclearOperatorCases {
    private static final net.minecraft.core.Direction UP = net.minecraft.core.Direction.UP;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private NuclearOperatorCases() { }

    public static void addTo(List<TestCase> cases) {
        cases.add(new Formation(Direction.XN, 270));
        cases.add(new Formation(Direction.XP, 90));
        cases.add(new Formation(Direction.ZN, 0));
        cases.add(new Formation(Direction.ZP, 180));
        cases.add(new Controls());
        cases.add(new SpentOutput());
        cases.add(new Hazards());
        cases.add(new ScadaTelemetry());
    }

    private static final class ScadaTelemetry extends Plant {
        @Override public String id() { return "aps02_scada_reactor_private_telemetry"; }

        @Override public void build(TestContext ctx) {
            install(ctx);
            BlockPos reactorPos = reactor.getBlockPos();
            NuclearReactorBinding binding = NuclearScadaTelemetry.capture(player, reactorPos);
            ctx.check("SCADA captures the installed reactor identity", reactor.binding().equals(binding), "");
            ctx.check("the operator reads the existing nuclear instrument snapshot",
                NuclearScadaTelemetry.read(player, boardPos, binding) != null, "");
            ServerPlayer bystander = new mods.eln.gametest.cases.TransportTestPlayer(ctx.level(),
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "scada-bystander"));
            ctx.check("an unauthorized operator cannot collect or read reactor data",
                NuclearScadaTelemetry.capture(bystander, reactorPos) == null &&
                    NuclearScadaTelemetry.read(bystander, boardPos, binding) == null, "");
            var stale = new NuclearReactorBinding(binding.dimension(), binding.position(), UUID.randomUUID());
            ctx.check("nuclear telemetry rejects replaced identity and out-of-range access",
                NuclearScadaTelemetry.read(player, boardPos, stale) == null &&
                    NuclearScadaTelemetry.read(player, reactorPos.offset(65, 0, 0), binding) == null, "");
        }

        @Override public void measure(TestContext ctx) { }
    }

    private record Formation(Direction front, float yaw) implements TestCase {
        @Override public String id() { return "nuclear_operator_board_" + front.name().toLowerCase(Locale.ROOT); }
        @Override public int width() { return 9; }
        @Override public int height() { return 7; }
        @Override public int depth() { return 7; }
        @Override public int floorDepth() { return 7; }

        @Override
        public void build(TestContext ctx) {
            BlockPos root = ctx.at(4, 1, 3);
            var kit = NuclearBoardContent.item(NuclearBoardContent.Device.BOARD).toStack().copyWithCount(2);
            var supported = NuclearBoardGeometry.at(root, front, 0).below();
            ctx.level().removeBlock(supported, false);
            ctx.check("three supports required before payment", !place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 2 && ctx.level().isEmptyBlock(root), "");
            ctx.level().setBlockAndUpdate(supported, Blocks.STONE.defaultBlockState());
            var blocked = NuclearBoardGeometry.at(root, front, 5);
            ctx.level().setBlockAndUpdate(blocked, Blocks.STONE.defaultBlockState());
            ctx.check("blocked edge rejects entire placement", !place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 2 && ctx.level().isEmptyBlock(root), "");
            ctx.level().removeBlock(blocked, false);
            ctx.check("kit produces six cells for one payment", place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 1, "");
            var board = (NuclearBoardEntity) ctx.level().getBlockEntity(root);
            ctx.check("formed board has the requested orientation", board.front() == front && board.isAvailable(ctx.level()), "");
            for (var control : Control.values()) {
                var hit = hit(ctx, root, front, control);
                ctx.check("native outline selects " + control, hit != null
                    && NuclearBoardBlock.control(ctx.level().getBlockState(hit.getBlockPos()), hit) == control, String.valueOf(hit));
            }
            ctx.level().destroyBlock(blocked, true);
            var drops = ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3),
                item -> item.getItem().is(NuclearBoardContent.item(NuclearBoardContent.Device.BOARD).get()));
            ctx.check("breaking a fragment refunds exactly one kit and clears owned cells",
                drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 1
                    && NuclearBoardItem.cells(NuclearBoardContent.Device.BOARD).stream()
                        .allMatch(cell -> ctx.level().isEmptyBlock(NuclearBoardGeometry.at(root, front, cell))), "");
            drops.forEach(ItemEntity::discard);
        }

        @Override public void measure(TestContext ctx) { }
    }

    private abstract static class Plant implements TestCase {
        ServerPlayer player;
        NuclearReactorController reactor;
        NuclearBoardEntity board;
        NuclearBoardEntity remote;
        BlockPos boardPos;
        BlockPos remotePos;
        @Override public int width() { return 9; }
        @Override public int height() { return 7; }
        @Override public int depth() { return 7; }
        @Override public int floorDepth() { return 7; }

        void install(TestContext ctx) {
            player = ctx.listener();
            player.setPos(Vec3.atBottomCenterOf(ctx.at(0, 1, 0)));
            var reactorPos = ctx.at(5, 1, 2);
            ctx.check("reactor placed", place(player, reactorPos, 270, NuclearReactorContent.KIT.toStack()), "");
            reactor = (NuclearReactorController) ctx.level().getBlockEntity(reactorPos);
            boardPos = ctx.at(2, 1, 4);
            remotePos = ctx.at(2, 1, 1);
            board = link(ctx, boardPos, NuclearBoardContent.Device.BOARD);
            remote = link(ctx, remotePos, NuclearBoardContent.Device.EMERGENCY);
            reactor.serverTick();
            var inlet = reactor.footprint().waterInlet();
            for (int i = 0; i < 16; i++) {
                ctx.check("native water fill " + i, reactor.fillWaterBucket(inlet.position(), inlet.outward().toEnumFacing()), "");
            }
            reactor.inventory().setItem(NuclearReactorInventory.FUEL, NuclearContent.FUEL_ASSEMBLY.toStack().copyWithCount(2));
            player.setPos(Vec3.atBottomCenterOf(ctx.at(0, 1, 2)));
        }

        private NuclearBoardEntity link(TestContext ctx, BlockPos pos, NuclearBoardContent.Device device) {
            var kit = NuclearBoardContent.item(device).toStack();
            var port = reactor.footprint().fuelInput();
            var facing = port.outward().toEnumFacing();
            player.setItemInHand(HAND, kit);
            player.setShiftKeyDown(true);
            try {
                var touch = new BlockHitResult(Vec3.atCenterOf(port.position()).relative(facing, .5), facing, port.position(), false);
                ctx.check("sneak-use on the fuel hatch copies the owning reactor address",
                    kit.useOn(new UseOnContext(player, HAND, touch)).consumesAction()
                        && reactor.binding().equals(NuclearPanelItem.target(kit)), "");
            } finally {
                player.setShiftKeyDown(false);
                player.setItemInHand(HAND, ItemStack.EMPTY);
            }
            ctx.check("installed " + device, place(player, pos, 270, kit), "");
            return (NuclearBoardEntity) ctx.level().getBlockEntity(pos);
        }

        void press(TestContext ctx, ServerPlayer actor, Control control) {
            var location = hit(ctx, boardPos, Direction.XN, control);
            ctx.level().getBlockState(location.getBlockPos()).useWithoutItem(ctx.level(), actor, location);
        }

        @Override
        public void measure(TestContext ctx) {
            for (var pos : List.of(boardPos, remotePos, reactor.getBlockPos())) ctx.level().removeBlock(pos, false);
            player.containerMenu = player.inventoryMenu;
        }
    }

    private static final class Controls extends Plant {
        @Override public String id() { return "nuclear_operator_linked_controls"; }
        @Override public int ticks() { return 125; }

        @Override
        public void build(TestContext ctx) {
            install(ctx);
            var redstoneIn = (ElectricalRedstoneInputElement) ctx.placeSix(Ids.six("Redstone-to-Voltage Converter"), boardPos.east());
            var visitor = ctx.player();
            visitor.setPos(Vec3.atBottomCenterOf(ctx.at(0, 1, 2)));
            ctx.after(2, () -> {
                press(ctx, visitor, Control.START);
                ctx.check("non-owner cannot start a paid charge", reactor.status().state() != NuclearReactorState.RUNNING
                    && reactor.inventory().getItem(0).getCount() == 2, "");
                press(ctx, player, Control.MANUAL);
            });
            ctx.after(7, () -> press(ctx, player, Control.A_UP));
            ctx.after(13, () -> {
                var internal = reactor.instruments();
                ctx.check("one physical bank moves while its peers stay inserted",
                    internal.position(0) == 90 && internal.position(1) == 100, internal.toString());
                press(ctx, player, Control.MASTER_UP);
            });
            ctx.after(20, () -> {
                var internal = reactor.instruments();
                ctx.check("master changes every bank by ten", internal.position(0) == 80 && internal.position(2) == 90, internal.toString());
                press(ctx, player, Control.START);
            });
            ctx.after(26, () -> {
                var menu = new NuclearBoardMenu(17, player.getInventory(), boardPos, boardPos, board.device(), UUID.randomUUID(), board);
                player.containerMenu = menu;
                ctx.check("authorized menu sets the wired auxiliary output", NuclearBoardMenu.handle(player,
                    new NuclearBoardMenu.Request(menu.containerId, menu.session(), NuclearOperatorCommand.AUXILIARY.ordinal(), 60)), "");
            });
            ctx.after(49, () -> {
                ctx.check("board drives the rear native redstone converter at nine fifteenths",
                    ctx.level().getBestNeighborSignal(boardPos.east()) == 9
                        && Math.abs(redstoneIn.outputGate.getU() - Eln.SVU * .6) < .05, "voltage " + redstoneIn.outputGate.getU());
                ctx.check("both devices see one live paid charge", board.instruments().equals(remote.instruments())
                    && board.instruments().mode() == NuclearOperation.Mode.MANUAL && reactor.inventory().getItem(0).getCount() == 1,
                    board.instruments().toString());
                press(ctx, player, Control.AUTOMATIC);
            });
            ctx.after(70, () -> {
                ctx.check("automatic mode releases the wired auxiliary signal", ctx.level().getBestNeighborSignal(boardPos.east()) == 0, "");
                var before = reactor.instruments();
                ctx.check("automatic increases paid output", before.mode() == NuclearOperation.Mode.AUTOMATIC
                    && before.output() > 50 && before.charge() < 2400, before.toString());
                remote.press(player, remotePos, Control.AZ5);
                press(ctx, player, Control.START);
                var after = reactor.instruments();
                ctx.check("remote AZ-5 stops and immediately refuses Start", after.mode() == NuclearOperation.Mode.EMERGENCY_SHUTDOWN
                    && after.charge() == before.charge() && after.output() == 0 && after.has(NuclearInstrumentation.EMERGENCY), after.toString());
                int reset = after.diagnostics().resetBlocks();
                ctx.check("AZ-5 reports simultaneous hold, rod insertion and residual work blockers",
                    (reset & NuclearDiagnostics.ResetBlock.RODS.bit()) != 0
                        && (reset & NuclearDiagnostics.ResetBlock.HOLD.bit()) != 0
                        && (reset & NuclearDiagnostics.ResetBlock.RESIDUAL.bit()) != 0
                        && after.trip() == NuclearOperation.Trip.EMERGENCY_BUTTON, after.toString());
                ctx.check("acknowledging alarms leaves the emergency latch and paid work",
                    reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true)
                        && reactor.instruments().has(NuclearInstrumentation.EMERGENCY), "");
                var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                var position = reactor.getBlockPos();
                ctx.level().removeBlockEntity(position);
                reactor = (NuclearReactorController) BlockEntity.loadStatic(position, ctx.level().getBlockState(position), saved,
                    ctx.level().registryAccess());
                ctx.level().setBlockEntity(reactor);
            });
            ctx.after(116, () -> {
                var instrument = reactor.instruments();
                ctx.check("native save restore preserves trip and never restarts", instrument.mode() == NuclearOperation.Mode.EMERGENCY_SHUTDOWN
                    && instrument.output() == 0 && instrument.position(3) == 100 && reactor.inventory().getItem(0).getCount() == 1,
                    instrument.toString());
                press(ctx, visitor, Control.RESET);
                ctx.check("unauthorized reset leaves the latch", reactor.instruments().has(NuclearInstrumentation.EMERGENCY), "");
                var menu = new NuclearBoardMenu(18, player.getInventory(), boardPos, boardPos, board.device(), UUID.randomUUID(), board);
                player.containerMenu = menu;
                ctx.check("a forged session cannot reset a latch", !NuclearBoardMenu.handle(player,
                    new NuclearBoardMenu.Request(menu.containerId, UUID.randomUUID(), NuclearOperatorCommand.RESET.ordinal(), 0)), "");
                ctx.check("an out-of-domain payload is rejected within the genuine session", !NuclearBoardMenu.handle(player,
                    new NuclearBoardMenu.Request(menu.containerId, menu.session(), NuclearOperatorCommand.DEMAND.ordinal(), 101)), "");
                ctx.check("eligible owner reset clears the latch and leaves work stopped", NuclearBoardMenu.handle(player,
                    new NuclearBoardMenu.Request(menu.containerId, menu.session(), NuclearOperatorCommand.RESET.ordinal(), 0))
                    && !reactor.instruments().has(NuclearInstrumentation.EMERGENCY)
                    && reactor.status().state() != NuclearReactorState.RUNNING, reactor.instruments().toString());
                ctx.check("reset retains the shutdown cause and the alarm transition history",
                    reactor.instruments().trip() == NuclearOperation.Trip.EMERGENCY_BUTTON
                        && reactor.instruments().diagnostics().history().stream()
                            .anyMatch(event -> (event.raised() & NuclearOperation.bit(NuclearOperation.Alarm.EMERGENCY)) != 0),
                    reactor.instruments().toString());
            });
            ctx.after(122, () -> {
                var running = reactor.apply(NuclearOperatorCommand.START, 0, true);
                ctx.check("deliberate Start resumes the paid charge after reset",
                    running && reactor.status().state() == NuclearReactorState.RUNNING && reactor.inventory().getItem(0).getCount() == 1,
                    reactor.instruments().toString());
            });
        }
    }

    private static final class SpentOutput extends Plant {
        @Override public String id() { return "nuclear_operator_spent_output_cause"; }
        @Override public int ticks() { return 30; }

        @Override public void build(TestContext ctx) {
            install(ctx);
            ctx.after(2, () -> ctx.check("the advanced reactor starts wet with one paid assembly",
                reactor.apply(NuclearOperatorCommand.START, 0, true), reactor.instruments().toString()));
            ctx.after(12, () -> reactor.inventory().setItem(NuclearReactorInventory.SPENT,
                NuclearReactorContent.SPENT_ASSEMBLY.toStack().copyWithCount(NuclearReactorContent.SPENT_ASSEMBLY.toStack().getMaxStackSize())));
            ctx.after(20, () -> {
                var reading = reactor.instruments();
                ctx.check("full spent storage reports the actual stop cause with adequate water and retained work",
                    reading.trip() == NuclearOperation.Trip.SPENT_OUTPUT && reading.has(NuclearInstrumentation.WATER_READY)
                        && !reading.has(NuclearInstrumentation.WASTE_ROOM) && reading.charge() > 0
                        && !reading.has(NuclearInstrumentation.EMERGENCY), reading.toString());
                var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("last_shutdown");
                ctx.check("the persisted shutdown snapshot records the authoritative protection condition",
                    saved.getStringOr("reason", "").equals("SPENT_OUTPUT") && saved.getDoubleOr("liquid_reserve", 0) > .15, saved.toString());
            });
        }
    }

    private static final class Hazards extends Plant {
        @Override public String id() { return "nuclear_operator_hazards"; }
        @Override public int ticks() { return 175; }
        @Override public void build(TestContext ctx) {
            install(ctx);
            boolean enabled = ElnConfig.nuclearHazards().enabled();
            ctx.after(2, () -> ctx.check("select manual", reactor.apply(NuclearOperatorCommand.MANUAL, 0, true), ""));
            ctx.after(3, () -> {
                reactor.apply(NuclearOperatorCommand.BANK_A, 0, true);
                reactor.apply(NuclearOperatorCommand.BANK_B, 0, true);
                reactor.apply(NuclearOperatorCommand.START, 0, true);
            });
            ctx.after(66, () -> ctx.check("only enabled hazards report instability warning",
                ((reactor.instruments().alarms() & NuclearOperation.bit(NuclearOperation.Alarm.WARNING)) != 0) == enabled,
                reactor.instruments().toString()));
            ctx.after(108, () -> ctx.check("only enabled hazards report critical warning",
                ((reactor.instruments().alarms() & NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL)) != 0) == enabled,
                reactor.instruments().toString()));
            ctx.after(139, () -> ctx.check("only enabled hazards can permanently fault the chassis", reactor.hasFailed() == enabled
                && reactor.instruments().has(NuclearInstrumentation.EMERGENCY) == enabled, reactor.instruments().toString()));
            ctx.after(148, () -> {
                boolean sandbox = ElnConfig.nuclearSandbox();
                ctx.check("meltdown requires the explicit sandbox and permanently blocks reset",
                    reactor.sandboxDamage() == sandbox && (reactor.instruments().trip() == NuclearOperation.Trip.MELTDOWN) == sandbox
                        && (!enabled || (reactor.instruments().diagnostics().resetBlocks()
                            & NuclearDiagnostics.ResetBlock.PERMANENT_DAMAGE.bit()) != 0), reactor.sandboxStatus().getString());
            });
            ctx.after(156, () -> {
                if (!ElnConfig.nuclearSandbox()) return;
                var at = reactor.getBlockPos();
                var stored = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                ctx.check("the chassis damage is durable", stored.getBooleanOr("sandbox_damage", false), stored.toString());
                ctx.level().destroyBlock(at, true);
                var salvage = ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(3));
                ctx.check("dismantling a sandbox-failed chassis salvages the unspent inventory without returning its kit",
                    salvage.stream().noneMatch(item -> item.getItem().is(NuclearReactorContent.KIT.get()))
                        && salvage.stream().mapToInt(item -> item.getItem().is(NuclearContent.FUEL_ASSEMBLY.get())
                            ? item.getItem().getCount() : 0).sum() == 1, salvage.toString());
                salvage.forEach(ItemEntity::discard);
            });
        }
    }

    private static boolean place(ServerPlayer player, BlockPos pos, float yaw, ItemStack kit) {
        var previous = player.getMainHandItem();
        player.setYRot(yaw);
        player.setItemInHand(HAND, kit);
        var under = pos.below();
        var hit = new BlockHitResult(Vec3.atCenterOf(under).relative(UP, .5), UP, under, false);
        try {
            return kit.useOn(new UseOnContext(player, HAND, hit)).consumesAction();
        } finally {
            player.setItemInHand(HAND, previous);
        }
    }

    private static BlockHitResult hit(TestContext ctx, BlockPos center, Direction front, Control control) {
        var local = new Vec3(0, control.y / 16 - .5, control.z / 16 - .5);
        var start = Vec3.atCenterOf(center).add(front.rotateFromXN(local.add(-1, 0, 0)));
        var end = Vec3.atCenterOf(center).add(front.rotateFromXN(local.add(.45, 0, 0)));
        int cell = (int) (control.y / 16) * 3 + (int) Math.floor(control.z / 16) + 1;
        var pos = NuclearBoardGeometry.at(center, front, cell);
        var state = ctx.level().getBlockState(pos);
        return state.getShape(ctx.level(), pos).clip(start, end, pos);
    }
}
