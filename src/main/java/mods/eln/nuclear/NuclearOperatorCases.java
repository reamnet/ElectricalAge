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
import net.minecraft.nbt.CompoundTag;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** GameTests using the same placement, ray selection and menu commands as the installed board. */
public final class NuclearOperatorCases {
    private static final net.minecraft.core.Direction UP = net.minecraft.core.Direction.UP;
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private NuclearOperatorCases() { }

    public static void addTo(List<TestCase> cases) {
        for (var device : List.of(NuclearBoardContent.Device.BOARD, NuclearBoardContent.Device.MAIN)) {
            cases.add(new Formation(Direction.XN, 270, device));
            cases.add(new Formation(Direction.XP, 90, device));
            cases.add(new Formation(Direction.ZN, 0, device));
            cases.add(new Formation(Direction.ZP, 180, device));
            cases.add(new Controls(device));
        }
        cases.add(new SpentOutput());
        cases.add(new ContinuousFuel());
        cases.add(new MixedGrades());
        cases.add(new PendingFuelReload());
        cases.add(new Hazards());
        cases.add(new PausedSandboxRepair());
        cases.add(new ManualSupply());
        cases.add(new ScadaTelemetry());
        cases.add(new NuclearFluidCases());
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
            ctx.after(3, () -> press(ctx, player, Control.START));
            ctx.after(33, () -> {
                var live = NuclearScadaTelemetry.read(player, boardPos, binding);
                ctx.check("SCADA receives measured fuel consumption from live server ticks",
                    live != null && live.centiWorkPerTick() > 0 && live.assemblySeconds() > 0 && live.fresh() == 1,
                    String.valueOf(live));
            });
        }
    }

    private record Formation(Direction front, float yaw, NuclearBoardContent.Device device) implements TestCase {
        @Override public String id() {
            return (device.main() ? "nuclear_operator_main_console_" : "nuclear_operator_board_") + front.name().toLowerCase(Locale.ROOT);
        }
        @Override public int width() { return 9; }
        @Override public int height() { return 7; }
        @Override public int depth() { return 7; }
        @Override public int floorDepth() { return 7; }

        @Override
        public void build(TestContext ctx) {
            BlockPos root = ctx.at(4, 1, 3);
            if (device.main() && front == Direction.XN) ctx.check("the renderer can resolve the console's OBJ catalog key",
                Eln.obj.getObj(device.id) != null, device.id);
            var kit = NuclearBoardContent.item(device).toStack().copyWithCount(2);
            var supported = NuclearBoardGeometry.at(root, front, device.main() ? 6 : 0).below();
            ctx.level().removeBlock(supported, false);
            ctx.check("every foundation support is required before payment", !place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 2 && ctx.level().isEmptyBlock(root), "");
            ctx.level().setBlockAndUpdate(supported, Blocks.STONE.defaultBlockState());
            var blocked = NuclearBoardGeometry.at(root, front, device.main() ? 9 : 5);
            ctx.level().setBlockAndUpdate(blocked, Blocks.STONE.defaultBlockState());
            ctx.check("blocked edge rejects entire placement", !place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 2 && ctx.level().isEmptyBlock(root), "");
            ctx.level().removeBlock(blocked, false);
            ctx.check("the whole footprint takes one kit", place(ctx.player(), root, yaw, kit)
                && kit.getCount() == 1, "");
            var board = (NuclearBoardEntity) ctx.level().getBlockEntity(root);
            ctx.check("formed board has the requested orientation", board.front() == front && board.isAvailable(ctx.level()), "");
            for (int cell : NuclearBoardItem.cells(device)) {
                var pos = NuclearBoardGeometry.at(root, front, cell);
                var part = (NuclearBoardEntity) ctx.level().getBlockEntity(pos);
                ctx.check("cell " + cell + " resolves to its exact controller",
                    part != null && part.cell() == cell && part.controller(ctx.level()) == board, String.valueOf(pos));
            }
            for (var control : Control.values()) {
                if (control.wing() && !device.main()) continue;
                var hit = hit(ctx, root, front, control);
                ctx.check("native outline selects " + control, hit != null
                    && NuclearBoardBlock.control(ctx.level().getBlockState(hit.getBlockPos()), hit) == control, String.valueOf(hit));
                if (control.wing()) ctx.check("the matching wing cap is in the packaged model",
                    Eln.obj.getObj(device.id).getPart(control.part()) != null, control.part());
            }
            ctx.level().destroyBlock(blocked, true);
            var drops = ctx.level().getEntitiesOfClass(ItemEntity.class, new AABB(root).inflate(3),
                item -> item.getItem().is(NuclearBoardContent.item(device).get()));
            ctx.check("breaking a fragment refunds exactly one kit and clears owned cells",
                drops.stream().mapToInt(item -> item.getItem().getCount()).sum() == 1
                    && NuclearBoardItem.cells(device).stream()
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
            install(ctx, true);
        }

        NuclearBoardContent.Device boardDevice() { return NuclearBoardContent.Device.BOARD; }

        void install(TestContext ctx, boolean fillVessel) {
            player = ctx.listener();
            player.setPos(Vec3.atBottomCenterOf(ctx.at(0, 1, 0)));
            var reactorPos = ctx.at(5, 1, 2);
            ctx.check("reactor placed", place(player, reactorPos, 270, NuclearReactorContent.KIT.toStack()), "");
            reactor = (NuclearReactorController) ctx.level().getBlockEntity(reactorPos);
            boardPos = ctx.at(2, 1, 4);
            remotePos = ctx.at(2, 1, 1);
            board = link(ctx, boardPos, boardDevice());
            remote = link(ctx, remotePos, NuclearBoardContent.Device.EMERGENCY);
            reactor.serverTick();
            var inlet = reactor.footprint().waterInlet();
            for (int i = 0; fillVessel && i < 16; i++) {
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
        private final NuclearBoardContent.Device device;

        Controls(NuclearBoardContent.Device device) { this.device = device; }

        @Override NuclearBoardContent.Device boardDevice() { return device; }
        @Override public String id() { return device.main() ? "nuclear_operator_main_console_controls" : "nuclear_operator_linked_controls"; }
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
                var access = device.main() ? NuclearBoardGeometry.at(boardPos, Direction.XN, 6) : boardPos;
                var menu = new NuclearBoardMenu(17, player.getInventory(), boardPos, access, board.device(), UUID.randomUUID(), board);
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
                    && before.output() > 50 && before.charge() < NuclearReactorWork.WORK_PER_GRADE, before.toString());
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

    private static final class MixedGrades extends Plant {
        @Override public String id() { return "nuclear_operator_mixed_grades"; }

        @Override public void build(TestContext ctx) {
            install(ctx);
            var duration = (ModConfigSpec.IntValue) ElnConfig.SPEC.getValues().get("nuclear.reactorFuelDurationTicks");
            int previous = duration.get();
            var inventory = reactor.inventory();
            try {
                duration.set(30);
                var grade1 = NuclearContent.FUEL_ASSEMBLY.toStack();
                var grade2 = grade1.copy();
                var grade3 = grade1.copy();
                grade2.set(NuclearGrade.COMPONENT.get(), 2);
                grade3.set(NuclearGrade.COMPONENT.get(), 3);
                inventory.setItem(NuclearReactorInventory.FUEL, grade1);
                ctx.check("one Start commissions the mixed supply", reactor.apply(NuclearOperatorCommand.START, 0, true), "");
                var port = reactor.footprint().fuelInput();
                var input = ctx.level().getCapability(Capabilities.Item.BLOCK, port.position(), port.outward().toEnumFacing());
                for (var next : List.of(grade2, grade3)) {
                    int grade = NuclearGrade.read(next).orElseThrow();
                    try (var tx = Transaction.openRoot()) {
                        ctx.check("hopper capability queues grade " + grade, input.insert(0, ItemResource.of(next), 1, tx) == 1, "");
                        tx.commit();
                    }
                    for (int tick = 0; tick < 50 && reactor.instruments().grade() != grade; tick++) {
                        reactor.beforeFluidStep(.05);
                        reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true);
                    }
                    var view = reactor.instruments();
                    ctx.check("fuel handoff changes grade, rating and spent count in the same running session",
                        view.mode() == NuclearOperation.Mode.AUTOMATIC && view.grade() == grade && view.fuel().cycles() == grade - 1
                            && view.fuel().lastGrade() == grade && view.generation().ratedThermal() == 40_000 * grade
                            && inventory.getItem(NuclearReactorInventory.SPENT).getCount() == grade - 1, view.toString());
                    ctx.check("board synchronization preserves the full grade and generation snapshot",
                        NuclearInstrumentation.read(view.write()).equals(view), "");
                }
            } finally {
                duration.set(previous);
            }
        }
    }

    private static final class ContinuousFuel extends Plant {
        @Override public String id() { return "nuclear_operator_continuous_fuel"; }

        @Override
        public void build(TestContext ctx) {
            install(ctx);
            var duration = (ModConfigSpec.IntValue) ElnConfig.SPEC.getValues().get("nuclear.reactorFuelDurationTicks");
            int previous = duration.get();
            var inventory = reactor.inventory();
            var fuel = NuclearContent.FUEL_ASSEMBLY.toStack();
            var spent = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            var port = reactor.footprint().fuelInput();
            var input = ctx.level().getCapability(Capabilities.Item.BLOCK, port.position(), port.outward().toEnumFacing());
            var exhaust = reactor.footprint().spentOutput();
            var output = ctx.level().getCapability(Capabilities.Item.BLOCK, exhaust.position(), exhaust.outward().toEnumFacing());
            int removed = 0;
            try {
                duration.set(48);
                try (var trial = Transaction.openRoot()) {
                    ctx.check("a speculative inventory write cannot arm the reactor",
                        input.insert(0, ItemResource.of(fuel), 9, trial) == 9
                            && !reactor.apply(NuclearOperatorCommand.START, 0, true), "");
                }
                ctx.check("rolling back an automation probe retains both original items", inventory.getItem(0).getCount() == 2, "");
                try (var tx = Transaction.openRoot()) {
                    ctx.check("the native fuel hatch accepts the queued assemblies", input.insert(0, ItemResource.of(fuel), 9, tx) == 9, "");
                    tx.commit();
                }
                var visitor = new mods.eln.gametest.cases.TransportTestPlayer(ctx.level(),
                    new com.mojang.authlib.GameProfile(UUID.randomUUID(), "fuel-visitor"));
                visitor.setPos(player.position());
                var menu = new NuclearBoardMenu(19, visitor.getInventory(), boardPos, boardPos, board.device(), UUID.randomUUID(), board);
                visitor.containerMenu = menu;
                visitor.setItemInHand(HAND, fuel.copy());
                for (var command : List.of(NuclearOperatorCommand.LOAD_ASSEMBLY, NuclearOperatorCommand.TAKE_SPENT,
                    NuclearOperatorCommand.TOGGLE_REFUEL)) {
                    ctx.check("the read-only visitor cannot send " + command, menu.stillValid(visitor)
                        && !NuclearBoardMenu.handle(visitor,
                            new NuclearBoardMenu.Request(menu.containerId, menu.session(), command.ordinal(), 0)), "");
                }
                ctx.check("denied menu actions leave the visitor item and the automated stock intact",
                    visitor.getMainHandItem().getCount() == 1 && inventory.getItem(0).getCount() == 11, "");
                press(ctx, player, Control.START);
                ctx.check("one physical Start pays exactly one assembly", work(ctx).getCompoundOrEmpty("active_charge")
                    .getIntOr("remaining_work", 0) == 192 && inventory.getItem(0).getCount() == 10, work(ctx).toString());

                duration.set(32);
                long cycles = 0;
                boolean continuouslyArmed = true;
                boolean conserved = true;
                for (int tick = 0; cycles < 11 && tick < 430; tick++) {
                    reactor.beforeFluidStep(.05);
                    var state = work(ctx);
                    cycles = state.getLongOr("completed_cycles", 0);
                    if (cycles < 11) {
                        continuouslyArmed &= state.getStringOr("state", "").equals("RUNNING")
                            && inventory.getItem(0).getCount() + cycles + 1 == 11
                            && state.getIntOr("charge_capacity", 0) == (cycles == 0 ? 192 : 128);
                    }
                    conserved &= cycles == inventory.getItem(1).getCount() + removed;
                    if (!inventory.getItem(1).isEmpty()) {
                        try (var tx = Transaction.openRoot()) {
                            removed += output.extract(0, ItemResource.of(spent), 1, tx);
                            tx.commit();
                        }
                    }
                }
                reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true);
                var wait = reactor.instruments();
                ctx.check("every exchange conserves stock and retains operation, with the new duration only on fresh loads",
                    continuouslyArmed && conserved, wait.toString());
                ctx.check("all eleven charges complete with one Start and exact paid work",
                    removed == 11 && wait.fuel().cycles() == 11 && wait.totalWork() == 192 + 10 * 128
                        && wait.mode() == NuclearOperation.Mode.WAITING_FOR_FUEL && wait.fuel().assemblySeconds() == -1,
                    wait.toString());
                try (var tx = Transaction.openRoot()) {
                    input.insert(0, ItemResource.of(fuel), 2, tx);
                    tx.commit();
                }
                for (int i = 0; i < 21; i++) reactor.beforeFluidStep(.05);
                reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true);
                var report = NuclearScadaTelemetry.read(player, boardPos, reactor.binding());
                ctx.check("SCADA reads the recovered session, runtime and remaining stocks",
                    report != null && report.state().equals("AUTOMATIC") && report.autoRefuel() && report.operatingPermission()
                        && report.fresh() == 1 && report.cycles() == 11 && report.fuelPercent() > 0
                        && report.assemblySeconds() > 0 && report.supplySeconds() > report.assemblySeconds()
                        && report.spent() == 0 && !report.spentBlocked() && report.shutdownReason().equals("FUEL_UNAVAILABLE"),
                    String.valueOf(report));

                int paid = work(ctx).getCompoundOrEmpty("active_charge").getIntOr("remaining_work", 0);
                inventory.setItem(1, spent.copyWithCount(spent.getMaxStackSize()));
                reactor.beforeFluidStep(.05);
                reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true);
                ctx.check("full output pauses with the active and queued fuel unchanged",
                    reactor.instruments().mode() == NuclearOperation.Mode.WAITING_FOR_OUTPUT && reactor.instruments().charge() == paid
                        && inventory.getItem(0).getCount() == 1, reactor.instruments().toString());
                try (var tx = Transaction.openRoot()) {
                    output.extract(0, ItemResource.of(spent), 1, tx);
                    tx.commit();
                }
                reactor.beforeFluidStep(.05);
                ctx.check("extraction resumes the same paid charge", work(ctx).getStringOr("state", "").equals("RUNNING")
                    && inventory.getItem(0).getCount() == 1, work(ctx).toString());
                inventory.setItem(1, spent.copyWithCount(spent.getMaxStackSize()));
                reactor.beforeFluidStep(.05);
                reactor.apply(NuclearOperatorCommand.STOP, 0, true);
                inventory.removeItem(1, 1);
                reactor.beforeFluidStep(.05);
                ctx.check("deliberate Stop while waiting disarms automatic recovery",
                    reactor.instruments().trip() == NuclearOperation.Trip.OPERATOR_STOP
                        && !work(ctx).getStringOr("state", "").equals("RUNNING") && inventory.getItem(0).getCount() == 1, work(ctx).toString());
            } finally {
                duration.set(previous);
            }
        }

        private CompoundTag work(TestContext ctx) {
            return reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear");
        }
    }

    private static final class PendingFuelReload extends Plant {
        @Override public String id() { return "nuclear_operator_pending_fuel_reload"; }

        @Override
        public void build(TestContext ctx) {
            install(ctx);
            var spent = NuclearReactorContent.SPENT_ASSEMBLY.toStack();
            reactor.inventory().setItem(1, spent.copyWithCount(spent.getMaxStackSize()));
            var saved = reactor.saveWithFullMetadata(ctx.level().registryAccess());
            // An exhausted legacy charge may be waiting for the single spent item to be deposited.
            saved.getCompoundOrEmpty("nuclear").putBoolean("pending_spent", true);
            var position = reactor.getBlockPos();
            ctx.level().removeBlockEntity(position);
            reactor = (NuclearReactorController) BlockEntity.loadStatic(position, ctx.level().getBlockState(position), saved,
                ctx.level().registryAccess());
            ctx.level().setBlockEntity(reactor);
            reactor.serverTick();
            reactor.beforeFluidStep(.05);
            ctx.check("reload preserves the paid output when the spent slot is full",
                reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear")
                    .getBooleanOr("pending_spent", false), "");
            reactor.inventory().removeItem(1, 2);
            reactor.beforeFluidStep(.05);
            reactor.beforeFluidStep(.05);
            ctx.check("reloaded output is deposited once without authorizing a fresh charge",
                reactor.inventory().getItem(1).getCount() == spent.getMaxStackSize() - 1
                    && reactor.inventory().getItem(0).getCount() == 2
                    && !reactor.saveWithFullMetadata(ctx.level().registryAccess()).getCompoundOrEmpty("nuclear")
                        .getBooleanOr("pending_spent", true), "");
        }
    }

    private static final class Hazards extends Plant {
        @Override public String id() { return "nuclear_operator_hazards"; }
        @Override public int ticks() { return 175; }
        @Override public void build(TestContext ctx) {
            install(ctx);
            boolean sandbox = ElnConfig.nuclearSandbox();
            boolean instability = ElnConfig.nuclearSandboxInstability();
            boolean terminal = instability && ElnConfig.nuclearSandboxMeltdown();
            boolean protectiveTrip = ElnConfig.nuclearHazards().enabled() && !sandbox;
            var visitor = ctx.player();
            ctx.after(2, () -> ctx.check("select manual", reactor.apply(NuclearOperatorCommand.MANUAL, 0, true), ""));
            ctx.after(3, () -> {
                reactor.apply(NuclearOperatorCommand.BANK_A, 0, true);
                reactor.apply(NuclearOperatorCommand.BANK_B, 0, true);
                reactor.apply(NuclearOperatorCommand.START, 0, true);
                ctx.check("only the authorized operator and enabled instability can arm the event",
                    !reactor.setSandboxIntensity(visitor, 70) && reactor.setSandboxIntensity(player, 70) == instability, "");
            });
            ctx.after(66, () -> ctx.check("sandbox and protected Manual report their own warnings",
                ((reactor.instruments().alarms() & NuclearOperation.bit(NuclearOperation.Alarm.WARNING)) != 0)
                    == (instability || protectiveTrip), reactor.instruments().toString()));
            ctx.after(80, () -> {
                if (instability) {
                    ctx.check("Stop ends generation during a running fictional event", reactor.apply(NuclearOperatorCommand.STOP, 0, true)
                        && reactor.instruments().work() == 0, "");
                }
            });
            ctx.after(108, () -> ctx.check("critical warning remains after a deliberate Stop in sandbox",
                ((reactor.instruments().alarms() & NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL)) != 0)
                    == (instability || protectiveTrip), reactor.instruments().toString()));
            ctx.after(139, () -> ctx.check("only the fictional terminal event permanently faults the chassis",
                reactor.hasFailed() == terminal && reactor.instruments().has(NuclearInstrumentation.EMERGENCY) == (terminal || protectiveTrip),
                reactor.instruments().toString()));
            ctx.after(148, () -> {
                ctx.check("meltdown requires explicit settings and permanently blocks reset",
                    reactor.sandboxDamage() == terminal && (reactor.instruments().trip() == NuclearOperation.Trip.MELTDOWN) == terminal
                        && ((reactor.instruments().diagnostics().resetBlocks()
                            & NuclearDiagnostics.ResetBlock.PERMANENT_DAMAGE.bit()) != 0) == terminal, reactor.sandboxStatus().getString());
                var stored = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                var receipt = stored.getCompoundOrEmpty("sandbox_receipt");
                ctx.check("terminal blast and debris receipt respect the enabled settings",
                    (receipt.getLongOr("tick", -1) >= 0) == terminal
                        && receipt.getBooleanOr("blast", false) == (terminal && ElnConfig.nuclearSandboxBlast())
                        && receipt.getIntOr("debris", 0) == (terminal ? ElnConfig.nuclearSandboxDebris() : 0), receipt.toString());
            });
            ctx.after(156, () -> {
                if (!terminal) return;
                var at = reactor.getBlockPos();
                var stored = reactor.saveWithFullMetadata(ctx.level().registryAccess());
                ctx.check("the chassis damage is durable and rejects another event", stored.getBooleanOr("sandbox_damage", false)
                    && !reactor.setSandboxIntensity(player, 100), stored.toString());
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

    private static final class PausedSandboxRepair extends Plant {
        int progress;

        @Override public String id() { return "nuclear_operator_sandbox_repair"; }
        @Override public int ticks() { return 90; }

        @Override public void build(TestContext ctx) {
            install(ctx);
            boolean active = ElnConfig.nuclearSandboxInstability();
            boolean wear = active && ElnConfig.nuclearSandboxDamage();
            ctx.after(2, () -> {
                reactor.apply(NuclearOperatorCommand.MANUAL, 0, true);
                ctx.check("sandbox repair fixture arms only with explicit instability enabled",
                    reactor.setSandboxIntensity(player, 50) == active, "");
            });
            ctx.after(70, () -> {
                var before = reactor.instruments();
                ctx.check("only enabled fictional wear damages a stopped chassis",
                    (before.damage() > 0) == wear && before.work() == 0, before.toString());
                if (wear) {
                    ctx.check("an active event blocks reset until the operator pauses it",
                        !reactor.apply(NuclearOperatorCommand.RESET, 0, true) && reactor.setSandboxIntensity(player, 0)
                            && reactor.apply(NuclearOperatorCommand.RESET, 0, true), "");
                } else if (active) reactor.setSandboxIntensity(player, 0);
                progress = reactor.instruments().sandboxProgress();
            });
            ctx.after(82, () -> {
                var after = reactor.instruments();
                ctx.check("stopped progression does not wear a repaired chassis again",
                    after.sandboxProgress() == progress && after.damage() == 0 && after.work() == 0, after.toString());
            });
        }
    }

    private static final class ManualSupply extends Plant {
        @Override public String id() { return "nuclear_operator_manual_supply"; }

        @Override public void build(TestContext ctx) {
            install(ctx, false);
            boolean sandbox = ElnConfig.nuclearSandbox();
            boolean event = ElnConfig.nuclearSandboxInstability();
            ctx.check("dry Auto cannot start or pay for an assembly",
                !reactor.apply(NuclearOperatorCommand.START, 0, true) && reactor.inventory().getItem(0).getCount() == 2, "");
            reactor.apply(NuclearOperatorCommand.MANUAL, 0, true);
            reactor.apply(NuclearOperatorCommand.MASTER, 0, true);
            reactor.apply(NuclearOperatorCommand.TOGGLE_REFUEL, 0, true);
            var duration = (ModConfigSpec.IntValue) ElnConfig.SPEC.getValues().get("nuclear.reactorFuelDurationTicks");
            int previous = duration.get();
            try {
                duration.set(52);
                ctx.check("only sandbox Manual starts with an empty vessel",
                    reactor.apply(NuclearOperatorCommand.START, 0, true) == sandbox, reactor.instruments().toString());
                ctx.check("fictional instability requires explicit activation", reactor.setSandboxIntensity(player, 70) == event, "");
                for (int i = 0; i < 84; i++) {
                    reactor.beforeFluidStep(.05);
                    reactor.serverTick();
                }
            } finally {
                duration.set(previous);
            }
            reactor.apply(NuclearOperatorCommand.ACKNOWLEDGE, 0, true);
            var snapshot = reactor.instruments();
            ctx.check("low water is still reported and the selected mode has not changed",
                !snapshot.has(NuclearInstrumentation.WATER_READY) && snapshot.manualSandbox() == sandbox
                    && snapshot.selected() == NuclearOperation.Mode.MANUAL, snapshot.toString());
            if (!sandbox) {
                ctx.check("protected Manual neither spends fuel nor damages a stopped chassis",
                    snapshot.totalWork() == 0 && snapshot.damage() == 0 && reactor.inventory().getItem(0).getCount() == 2, "");
                return;
            }
            ctx.check("warning and damage coexist with paid operation across automatic refueling",
                snapshot.mode() == NuclearOperation.Mode.MANUAL && (snapshot.damage() > 0) == (event && ElnConfig.nuclearSandboxDamage()) && !snapshot.failed()
                    && snapshot.has(NuclearInstrumentation.OPERATING_PERMISSION)
                    && ((snapshot.alarms() & NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL)) != 0) == event
                    && snapshot.fuel().cycles() == 1 && snapshot.fuel().spent() == 1 && snapshot.fuel().fresh() == 0,
                snapshot.toString());
            reactor.apply(NuclearOperatorCommand.AZ5, 0, true);
            int paid = reactor.instruments().charge();
            for (int i = 0; i < 30; i++) reactor.beforeFluidStep(.05);
            ctx.check("AZ-5 halts a dry sandbox without clearing paid work or switching modes",
                !reactor.apply(NuclearOperatorCommand.START, 0, true)
                    && !reactor.apply(NuclearOperatorCommand.AUTOMATIC, 0, true)
                    && reactor.instruments().has(NuclearInstrumentation.EMERGENCY)
                    && reactor.instruments().charge() == paid, reactor.instruments().toString());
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
        int cell = control.wing() ? (control.wingRow < 6 ? 6 : 7)
            : (int) (control.y / 16) * 3 + (int) Math.floor(control.z / 16) + 1;
        var pos = NuclearBoardGeometry.at(center, front, cell);
        var state = ctx.level().getBlockState(pos);
        return state.getShape(ctx.level(), pos).clip(start, end, pos);
    }
}
