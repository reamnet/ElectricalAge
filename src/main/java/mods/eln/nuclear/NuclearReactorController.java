package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.fluid.FluidWorld;
import mods.eln.fluid.GhostPortHost;
import mods.eln.misc.Direction;
import mods.eln.misc.Dimensions;
import mods.eln.nuclear.hazard.NuclearHazardSettings;
import mods.eln.nuclear.hazard.NuclearHazardSource;
import mods.eln.nuclear.hazard.NuclearHazards;
import mods.eln.nuclear.hazard.NuclearSandbox;
import mods.eln.nuclear.hazard.NuclearSandboxSequence;
import mods.eln.sim.Ambient;
import mods.eln.sim.fluid.FluidDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class NuclearReactorController extends BlockEntity implements FluidDevice, GhostPortHost {
    private static final Set<NuclearReactorController> CONNECTED = new LinkedHashSet<>();

    private final NuclearReactorFootprint footprint;
    private final NuclearReactorInventory inventory = new NuclearReactorInventory(this);
    private final NuclearReactorFluid fluid;
    private final List<FluidPort> ports;
    private final List<FluidPort> industrialPorts;
    private NuclearReactorBinding binding;
    private UUID owner;
    private NuclearReactorWork work = new NuclearReactorWork();
    private NuclearOperation operation = new NuclearOperation();
    private CompoundTag lastShutdown = new CompoundTag();
    private boolean operatingPermission;
    private NuclearOperation.Mode fuelWait;
    private boolean sandboxDamage;
    private boolean breachedHousing;
    private NuclearSandboxSequence sandbox = new NuclearSandboxSequence();
    private int sandboxBlocksRemoved;
    private CompoundTag sandboxReceipt = new CompoundTag();
    private NuclearInstrumentation instruments = NuclearInstrumentation.OFFLINE;
    private final NuclearFuelTelemetry.Meter fuelMeter = new NuclearFuelTelemetry.Meter();
    private int sampledWork;
    private int sampledHeat;
    private int sampledTicks;
    private final long[] hatchUntil = new long[2];
    private int hatchMotion;
    private boolean formed;
    private boolean connected;
    private boolean removing;
    private NuclearDisplayState display = NuclearDisplayState.UNFORMED;
    private long stoppingUntil = Long.MIN_VALUE;
    private long lastTelemetry = Long.MIN_VALUE;
    private NuclearReactorStatus published = NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF);

    NuclearReactorController(BlockPos pos, BlockState state) {
        super(NuclearReactorContent.CONTROLLER_TYPE.get(), pos, state);
        footprint = new NuclearReactorFootprint(pos,
            Direction.fromIntMinecraftSide(state.getValue(BlockStateProperties.HORIZONTAL_FACING).get3DDataValue()));
        fluid = new NuclearReactorFluid(pos.getY());
        ports = fluid.ports(footprint, false);
        industrialPorts = fluid.ports(footprint, true);
    }

    public NuclearReactorFootprint footprint() { return footprint; }
    public NuclearReactorBinding binding() { return binding; }
    public NuclearReactorInventory inventory() { return inventory; }
    public NuclearReactorStatus status() { return published; }
    NuclearInstrumentation instruments() { return instruments; }
    boolean fuelLoading() { return operation.fuelLoading(); }
    boolean wasteExtraction() { return operation.wasteExtraction(); }
    mods.eln.sim.fluid.FluidNode equipmentPort(boolean inlet) { return fluid.equipmentPort(inlet); }

    NuclearCommandFeedback transferAssembly(ServerPlayer player, boolean load) {
        if (!canAutomate() || !authorized(player)) return NuclearCommandFeedback.UNAVAILABLE;
        if (load) {
            var held = player.getMainHandItem();
            var stored = inventory.getItem(NuclearReactorInventory.FUEL);
            if (!inventory.canPlaceItem(NuclearReactorInventory.FUEL, held)) return NuclearCommandFeedback.FUEL;
            if (!stored.isEmpty() && (!ItemStack.isSameItemSameComponents(stored, held)
                || stored.getCount() >= inventory.getMaxStackSize(stored))) return NuclearCommandFeedback.INVENTORY;
            inventory.setItem(NuclearReactorInventory.FUEL, held.copyWithCount(stored.getCount() + 1));
            held.shrink(1);
        } else {
            var spent = inventory.getItem(NuclearReactorInventory.SPENT);
            if (!wasteExtraction() || spent.isEmpty()) return NuclearCommandFeedback.NO_SPENT;
            if (player.getInventory().getFreeSlot() < 0 && player.getInventory().getSlotWithRemainingSpace(spent) < 0)
                return NuclearCommandFeedback.INVENTORY;
            if (!player.getInventory().add(spent.copyWithCount(1))) return NuclearCommandFeedback.INVENTORY;
            inventory.removeItem(NuclearReactorInventory.SPENT, 1);
        }
        player.getInventory().setChanged();
        operateHatch(load ? NuclearReactorInventory.FUEL : NuclearReactorInventory.SPENT);
        return NuclearCommandFeedback.ACCEPTED;
    }

    void form(NuclearReactorBinding identity, UUID placer) {
        if (formed || binding != null) throw new IllegalStateException("Controller already bound");
        binding = identity;
        owner = placer;
        formed = true;
        setChanged();
    }

    boolean claims(BlockPos position) {
        return formed && binding != null && !isRemoved() && footprint.cells().contains(position)
            && (!breachedHousing || position.getY() != worldPosition.getY() + 2);
    }

    public static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.isInWorldBounds(pos) && level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    static BlockEntity loadedEntity(ServerLevel level, BlockPos pos) {
        if (!level.isInWorldBounds(pos)) return null;
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        var entity = chunk.getBlockEntity(pos);
        return entity != null && entity.isValidBlockState(chunk.getBlockState(pos)) ? entity : null;
    }

    public static NuclearReactorController resolve(ServerLevel world, NuclearReactorBinding address) {
        if (address == null || !address.dimension().equals(world.dimension().identifier())) return null;
        return loadedEntity(world, address.position()) instanceof NuclearReactorController reactor
            && !reactor.isRemoved() && address.equals(reactor.binding) ? reactor : null;
    }

    private NuclearReactorFootprint.Recognition recognize(ServerLevel server) {
        return footprint.recognize(pos -> {
            if (breachedHousing && pos.getY() == worldPosition.getY() + 2) return NuclearReactorFootprint.CellState.OWNED;
            if (!isLoaded(server, pos)) return NuclearReactorFootprint.CellState.UNLOADED;
            var found = loadedEntity(server, pos);
            if (found == null || found.isRemoved()
                || found.getBlockState().getValueOrElse(BlockStateProperties.HORIZONTAL_FACING, null)
                    != getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING)) {
                return NuclearReactorFootprint.CellState.MISMATCH;
            }
            boolean owned = pos.equals(worldPosition) ? found == this
                : found instanceof NuclearReactorFragment fragment && binding.equals(fragment.binding());
            return owned ? NuclearReactorFootprint.CellState.OWNED : NuclearReactorFootprint.CellState.MISMATCH;
        });
    }

    private void validateStructure() {
        if (!(level instanceof ServerLevel server) || !formed || binding == null || isRemoved()) return;
        if (!binding.dimension().equals(server.dimension().identifier())) {
            invalidate();
            return;
        }
        switch (recognize(server)) {
            case FORMED -> connect();
            case SUSPENDED -> suspend();
            case INVALID -> invalidate();
        }
    }

    static void validateConnected() {
        for (NuclearReactorController controller : List.copyOf(CONNECTED)) controller.validateStructure();
    }

    public static int sampleActiveHazards(ServerLevel world, BlockPos position, NuclearHazardSettings settings) {
        int points = 0;
        for (NuclearReactorController controller : CONNECTED) {
            if (controller.level != world) continue;
            int strength = switch (controller.work.state()) {
                case RUNNING -> 4 + 4 * controller.work.charge().map(NuclearActiveCharge::grade).orElse(NuclearGrade.BASE);
                case COOLDOWN -> 2;
                default -> 0;
            };
            if (strength == 0) continue;
            var source = new NuclearHazardSource(controller.binding, strength, settings.radiusCap());
            int contribution = source.sample(position);
            if (contribution == 0 || resolve(world, controller.binding) != controller) continue;
            points = Math.min(settings.pointCap(), points + contribution);
            if (points == settings.pointCap()) break;
        }
        return points;
    }

    public boolean hasFailed() {
        return work.state() == NuclearReactorState.FAILED;
    }

    boolean sandboxDamage() { return sandboxDamage; }
    boolean breachedHousing() { return breachedHousing; }
    boolean manualSandbox() { return ElnConfig.nuclearSandbox() && operation.selected() == NuclearOperation.Mode.MANUAL; }

    public Component sandboxStatus() {
        return Component.literal("Identity " + (binding == null ? "unformed" : binding.identity()) + ", state " + work.state()
            + ", mode " + operation.selected() + ", manual sandbox " + manualSandbox()
            + ", fictional stage " + sandbox.stage() + ", instability " + sandbox.percent() + "/100, intensity " + sandbox.intensity()
            + ", chassis damage " + work.damage() + "/100, terminal " + sandboxDamage
            + ", decorations removed " + sandboxBlocksRemoved + ", terminal effects " + sandboxReceipt + ", last shutdown " + lastShutdown);
    }

    void serverTick() {
        if (formed && !connected) validateStructure();
        if (connected && level instanceof ServerLevel server && ElnConfig.nuclearSandboxInstability()) {
            advanceSandbox(server);
        }
        publish();
    }

    public boolean setSandboxIntensity(ServerPlayer player, int value) {
        if (!canAutomate() || !authorized(player) || !player.mayBuild()
            || !player.level().mayInteract(player, worldPosition) || !ElnConfig.nuclearSandboxInstability()
            || hasFailed() || value > 0 && !manualSandbox() && sandbox.intensity() == 0
            || !sandbox.setIntensity(value)) return false;
        setChanged();
        publish(level.getGameTime(), true);
        return true;
    }

    public boolean clearSandboxZone(ServerPlayer player, BlockPos touched) {
        if (!(level instanceof ServerLevel server) || !sandboxDamage || !hasFailed() || !authorized(player)
            || !claims(touched) || !player.mayBuild() || !server.mayInteract(player, touched)
            || !server.mayInteract(player, worldPosition) || ElnConfig.nuclearSandboxContamination() == 0
            || NuclearHazards.wornProtection(player).rating() == 0) return false;
        return NuclearSandbox.clearContamination(server, binding);
    }

    private void advanceSandbox(ServerLevel server) {
        if (hasFailed()) return;
        var stage = sandbox.stage();
        int previous = sandbox.percent();
        boolean terminal = sandbox.tick(true, ElnConfig.nuclearSandboxMeltdown());
        if (sandbox.percent() > previous && ElnConfig.nuclearSandboxDamage())
            work.wearFromInstability(sandbox.percent());
        if (terminal) {
            sandboxDamage = true;
            work.failFromInstability();
            stopWork();
            operation.terminalFailure(server.getGameTime());
            recordShutdown(activeGrade());
            setChanged();
            var effects = NuclearSandbox.meltdown(server, worldPosition, owner);
            sandboxBlocksRemoved = effects.decorations();
            sandboxReceipt.putLong("tick", server.getGameTime());
            sandboxReceipt.putBoolean("blast", effects.blast());
            sandboxReceipt.putInt("debris", effects.debris());
            sandboxReceipt.putInt("entities", effects.entities());
            sandboxReceipt.putBoolean("contamination", NuclearSandbox.recordContamination(server, binding));
            if (ElnConfig.nuclearSandboxHousing()) breachHousing(server);
        } else {
            var next = sandbox.stage();
            if (next != NuclearSandboxSequence.Stage.NORMAL && sandbox.intensity() > 0
                && (stage != next || server.getGameTime() % 30 == 0)) {
                NuclearSandbox.warn(server, worldPosition, next, stage != next);
            }
        }
        if (sandbox.intensity() > 0 || previous != sandbox.percent()) markOperatingStateDirty();
    }

    private void breachHousing(ServerLevel world) {
        var player = owner == null ? null : world.getPlayerByUUID(owner);
        if (player == null || !player.mayBuild() || player.isSpectator()
            || player.blockPosition().distSqr(worldPosition) > 32 * 32) return;
        var roof = footprint.cells().stream().filter(pos -> pos.getY() == worldPosition.getY() + 2).toList();
        for (BlockPos pos : roof) {
            if (!(loadedEntity(world, pos) instanceof NuclearReactorFragment part) || !binding.equals(part.binding())
                || !NuclearSandbox.mayRemove(world, player, pos)) return;
        }
        breachedHousing = true;
        for (BlockPos pos : roof) world.removeBlock(pos, false);
        FluidWorld.changed(this);
        setChanged();
    }

    private void connect() {
        if (connected) return;
        connected = true;
        CONNECTED.add(this);
        fluid.shell.ambient = Ambient.relative(level, worldPosition);
        Eln.simulator.addThermalLoad(fluid.shell);
        FluidWorld.add(this);
        publishPorts();
        publish();
    }

    private void detach() {
        if (!connected) return;
        connected = false;
        CONNECTED.remove(this);
        FluidWorld.remove(this);
        Eln.simulator.removeThermalLoad(fluid.shell);
        publishPorts();
    }

    private void publishPorts() {
        if (level instanceof ServerLevel server) {
            for (var port : List.of(footprint.fuelInput(), footprint.spentOutput())) {
                if (isLoaded(server, port.position())) server.invalidateCapabilities(port.position());
            }
            for (var port : ports) {
                var pos = BlockPos.of(port.pos());
                if (isLoaded(server, pos)) server.getChunkSource().blockChanged(pos);
            }
        }
    }

    void suspend() {
        suspend(NuclearOperation.Trip.STRUCTURE_UNAVAILABLE);
    }

    private void suspend(NuclearOperation.Trip reason) {
        boolean wasOperating = running() || operatingPermission;
        stopWork();
        if (wasOperating) {
            operation.ended(reason);
            recordShutdown(activeGrade());
        }
        operation.suspend();
        detach();
        if (wasOperating) markOperatingStateDirty();
        publish();
    }

    private void markOperatingStateDirty() {
        if (level instanceof ServerLevel server) {
            // setChanged() can renew temporary chunk tickets through vanilla's save and neighbour lookups.
            var chunk = server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
            if (chunk != null) chunk.markUnsaved();
        }
    }

    void invalidate() {
        if (!formed) return;
        formed = false;
        suspend(NuclearOperation.Trip.STRUCTURE_DAMAGED);
        setChanged();
        eraseFragments();
    }

    private void eraseFragments() {
        if (!(level instanceof ServerLevel server) || binding == null) return;
        for (BlockPos pos : footprint.cells()) {
            if (loadedEntity(server, pos) instanceof NuclearReactorFragment part && binding.equals(part.binding())) {
                server.removeBlock(pos, false);
            }
        }
    }

    boolean canAutomate() {
        return connected && !isRemoved() && level instanceof ServerLevel server
            && server.getServer().isSameThread() && resolve(server, binding) == this;
    }

    boolean authorized(ServerPlayer player) {
        return level == player.level() && !player.isSpectator() && (player.getUUID().equals(owner)
            || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    void operateHatch(int slot) {
        if (level instanceof ServerLevel server && connected && slot >= 0 && slot < hatchUntil.length) {
            hatchUntil[slot] = server.getGameTime() + 15;
            publish(server.getGameTime(), true);
        }
    }

    boolean hatchInUse(int slot) { return (hatchMotion & 1 << slot) != 0; }

    boolean fillWaterBucket(BlockPos position, net.minecraft.core.Direction face) {
        var inlet = footprint.waterInlet();
        if (!connected || !inlet.position().equals(position) || inlet.outward().toEnumFacing() != face) return false;
        if (!fluid.fillWaterBucket()) return false;
        setChanged();
        return true;
    }

    boolean apply(NuclearReactorControls.Action action) {
        return apply(action == NuclearReactorControls.Action.START ? NuclearOperatorCommand.START
            : NuclearOperatorCommand.STOP, 0, false);
    }

    boolean apply(NuclearOperatorCommand command, int value, boolean advanced) {
        if (!command.valid(value)) return false;
        validateStructure();
        if (!connected || !(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return false;
        long tick = server.getGameTime();
        boolean wasOperating = running() || operatingPermission;
        boolean emergency = operation.emergency();
        boolean accepted = switch (command) {
            case START -> start(advanced);
            case STOP -> {
                if (wasOperating) {
                    stoppingUntil = tick + 12;
                    operation.ended(NuclearOperation.Trip.OPERATOR_STOP);
                }
                operation.stop(tick);
                stopWork();
                yield true;
            }
            case MANUAL -> !hasFailed() && operation.select(NuclearOperation.Mode.MANUAL, ElnConfig.nuclearSandbox());
            case AUTOMATIC -> !hasFailed() && operation.select(NuclearOperation.Mode.AUTOMATIC);
            case DEMAND -> operation.demand(value);
            case LIMIT -> operation.limit(value);
            case AUXILIARY -> operation.auxiliary(value);
            case TOGGLE_FUEL -> operation.toggleFuel();
            case TOGGLE_WASTE -> operation.toggleWaste();
            case TOGGLE_REFUEL -> operation.toggleRefuel();
            case BANK_A, BANK_B, BANK_C, BANK_D, MASTER -> operation.target(command.bank(), value);
            case HOLD -> operation.hold();
            case AZ5 -> {
                stopWork();
                operation.emergency(NuclearOperation.Trip.EMERGENCY_BUTTON, tick);
                yield true;
            }
            case RESET -> {
                if (!canReset() || !work.repair()) yield false;
                if (operation.emergency()) operation.reset(true);
                yield true;
            }
            case ACKNOWLEDGE -> {
                operation.acknowledge(currentAlarms());
                yield true;
            }
            case FLUID_ACTION, SANDBOX_INTENSITY, LAMP_TEST, EQUIPMENT_LINK, EQUIPMENT_UNLINK, EQUIPMENT_SET, EQUIPMENT_AUTO,
                LOAD_ASSEMBLY, TAKE_SPENT, WING_CONTROL -> false;
        };
        if (accepted) {
            if (fuelWait != null && !operation.autoRefuel()) {
                operation.ended(operation.trip());
                stopWork();
            }
            if (command == NuclearOperatorCommand.STOP && wasOperating || command == NuclearOperatorCommand.AZ5 && !emergency) {
                recordShutdown(activeGrade());
            }
            setChanged();
            publish(tick, true);
        }
        return accepted;
    }

    boolean nudgeBankGroup(int delta) {
        validateStructure();
        if (!canAutomate() || !operation.nudge(NuclearOperation.BANKS, delta)) return false;
        setChanged();
        publish(level.getGameTime(), true);
        return true;
    }

    private boolean start(boolean advanced) {
        if (operatingPermission || operation.emergency() || (advanced || operation.advanced()) && !inventory.hasSpentRoom()) return false;
        int grade = inputGrade();
        if (!work.canStart(grade, fluid.water(), cooled(), manualSandbox())) return false;
        if (!inventory.exchange(false, work.charge().isEmpty(), () -> activate(grade))) return false;
        operatingPermission = true;
        fuelWait = null;
        if ((advanced || work.upgradedCharge()) && operation.selected() == NuclearOperation.Mode.AUTOMATIC)
            operation.select(NuclearOperation.Mode.AUTOMATIC);
        return true;
    }

    private int inputGrade() {
        return fuelLoading() ? NuclearReactorInventory.fuelGrade(inventory.getItem(NuclearReactorInventory.FUEL)) : 0;
    }

    private int activeGrade() {
        return work.charge().map(NuclearActiveCharge::grade).orElseGet(this::inputGrade);
    }

    private boolean running() { return work.state() == NuclearReactorState.RUNNING; }

    private boolean industrialSteamCircuit() {
        return FluidWorld.devicesOn(fluid.equipmentPort(false)).stream().anyMatch(device ->
            device instanceof mods.eln.oil.SteamGeneratorElement turbine && turbine.ratedElectricalWatts() > 4_000
                || device instanceof mods.eln.mechanical.ShaftSteamTurbineElement);
    }

    private void activate(int grade) {
        work.activate(grade, ElnConfig.reactorFuelDurationTicks(), industrialSteamCircuit());
        if (fluid.setIndustrial(work.upgradedCharge())) FluidWorld.changed(this);
    }

    private void stopWork() {
        operatingPermission = false;
        fuelWait = null;
        work.stop();
        fuelMeter.idle();
    }

    /** Delivers paid waste even when stopped. Only an armed, healthy operating session can load automatically. */
    private void serviceFuel(long tick) {
        if (running()) return;
        boolean deposit = work.pendingSpent() && inventory.hasSpentRoom();
        int grade = inputGrade();
        boolean load = work.charge().isEmpty();
        boolean resume = operatingPermission && operation.autoRefuel() && !operation.emergency()
            && (!work.pendingSpent() || deposit) && inventory.hasSpentRoom(deposit ? 2 : 1)
            && work.canContinue(grade, fluid.water(), manualSandbox());
        if (!deposit && !resume) return;
        inventory.exchange(deposit, resume && load, () -> {
            if (deposit) work.acknowledgeSpent();
            if (resume) {
                activate(grade);
                fuelWait = null;
                if (load) operation.refueled(tick, grade);
            }
        });
    }

    private void updateFuelWait(int grade) {
        if (!operatingPermission || running()) return;
        NuclearOperation.Mode next;
        NuclearOperation.Trip reason;
        if (work.pendingSpent() || !inventory.hasSpentRoom()) {
            next = NuclearOperation.Mode.WAITING_FOR_OUTPUT;
            reason = NuclearOperation.Trip.SPENT_OUTPUT;
        } else if (activeGrade() == 0) {
            next = NuclearOperation.Mode.WAITING_FOR_FUEL;
            reason = NuclearOperation.Trip.FUEL_UNAVAILABLE;
        } else {
            next = NuclearOperation.Mode.WAITING_FOR_WATER;
            reason = NuclearOperation.Trip.COOLANT_UNAVAILABLE;
        }
        if (next != fuelWait) {
            fuelWait = next;
            operation.paused(reason);
            recordShutdown(grade);
        }
    }

    private boolean cooled() { return fluid.shellKelvin() <= NuclearReactorFluid.REARM_K; }

    private boolean canReset() {
        return level != null && resetBlocks(level.getGameTime()) == 0;
    }

    private int resetBlocks(long tick) {
        boolean manualSandbox = manualSandbox();
        boolean unstable = operation.risk() >= NuclearOperation.WARNING_RISK
            || ElnConfig.nuclearSandboxInstability() && sandbox.intensity() > 0;
        return (operation.emergency() || work.damage() > 0 ? 0 : NuclearDiagnostics.ResetBlock.NO_FAULT.bit())
            | (hasFailed() ? NuclearDiagnostics.ResetBlock.PERMANENT_DAMAGE.bit() : 0)
            | (work.state() == NuclearReactorState.RUNNING ? NuclearDiagnostics.ResetBlock.RUNNING.bit() : 0)
            | (work.residualWork() > 0 ? NuclearDiagnostics.ResetBlock.RESIDUAL.bit() : 0)
            | (manualSandbox || cooled() ? 0 : NuclearDiagnostics.ResetBlock.HOT.bit())
            | (manualSandbox || waterReady() ? 0 : NuclearDiagnostics.ResetBlock.LOW_WATER.bit())
            | (unstable ? NuclearDiagnostics.ResetBlock.UNSTABLE.bit() : 0)
            | (operation.rodsInserted() ? 0 : NuclearDiagnostics.ResetBlock.RODS.bit())
            | (operation.holdTicks(tick) > 0 ? NuclearDiagnostics.ResetBlock.HOLD.bit() : 0);
    }

    NuclearCommandFeedback rejection(NuclearOperatorCommand command) {
        if (!connected || level == null) return NuclearCommandFeedback.UNAVAILABLE;
        if (command == NuclearOperatorCommand.RESET) return NuclearCommandFeedback.RESET;
        if (hasFailed() && (command == NuclearOperatorCommand.START || command == NuclearOperatorCommand.MANUAL
            || command == NuclearOperatorCommand.AUTOMATIC)) return NuclearCommandFeedback.FAILED;
        if (operation.emergency()) return NuclearCommandFeedback.EMERGENCY;
        if (command == NuclearOperatorCommand.START) {
            if (work.state() == NuclearReactorState.RUNNING) return NuclearCommandFeedback.RUNNING;
            if (work.residualWork() > 0 || !manualSandbox() && !cooled()) return NuclearCommandFeedback.COOLDOWN;
            if (!manualSandbox() && !waterReady()) return NuclearCommandFeedback.WATER;
            if (work.pendingSpent() || !inventory.hasSpentRoom()) return NuclearCommandFeedback.SPENT;
            return NuclearCommandFeedback.FUEL;
        }
        if (command.bank() >= 0 && command.bank() <= NuclearOperation.BANKS
            || command == NuclearOperatorCommand.HOLD || command == NuclearOperatorCommand.AUXILIARY)
            return NuclearCommandFeedback.MANUAL;
        return NuclearCommandFeedback.UNSUPPORTED;
    }

    private void recordShutdown(int grade) {
        lastShutdown = new CompoundTag();
        lastShutdown.putString("reason", operation.trip().name());
        if (level != null) lastShutdown.putLong("tick", level.getGameTime());
        lastShutdown.putInt("grade", grade);
        lastShutdown.putInt("work", work.remainingWork());
        lastShutdown.putInt("residual_work", work.residualWork());
        lastShutdown.putInt("damage", work.damage());
        lastShutdown.putDouble("liquid_reserve", fluid.water());
        lastShutdown.putDouble("shell_k", fluid.shellKelvin());
        lastShutdown.putDouble("steam_bar", fluid.steamBar());
        lastShutdown.putDouble("steam_mb_s", fluid.steamRate());
        lastShutdown.putDouble("coolant_kg_s", fluid.coolantRate());
    }

    private boolean waterReady() { return fluid.water() >= NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, activeGrade())); }

    private int currentAlarms() {
        return operation.alarms(waterReady(), activeGrade() > 0, !work.pendingSpent() && inventory.hasSpentRoom(), work.damage() > 0, sandbox.percent());
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || server.restoringBlockSnapshots || removing) return;
        removing = true;
        invalidate();
        detach();
        if (work.pendingSpent()) {
            work.acknowledgeSpent();
            Block.popResource(server, pos, NuclearReactorContent.SPENT_ASSEMBLY.toStack());
        }
        Containers.dropContents(server, pos, inventory);
    }

    @Override
    public void setRemoved() {
        detach();
        stopWork();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() { suspend(); }

    @Override
    public Object fluidLevel() { return Dimensions.id(level); }

    @Override
    public long fluidPos() { return worldPosition.asLong(); }

    @Override
    public List<FluidPort> fluidPorts() {
        if (!connected) return List.of();
        var current = fluid.industrial() ? industrialPorts : ports;
        return breachedHousing ? List.of(current.getFirst()) : current;
    }

    @Override
    public List<Link> fluidLinks() { return connected ? fluid.links() : List.of(); }

    @Override
    public List<Vent> fluidVents() { return connected && !breachedHousing ? fluid.vents() : List.of(); }

    @Override
    public void beforeFluidStep(double dt) {
        fluid.beforeStep(dt);
        var prior = work.state();
        var hazards = ElnConfig.nuclearHazards();
        long tick = level.getGameTime();
        serviceFuel(tick);
        int grade = activeGrade();
        int remaining = work.remainingWork();
        int priorDamage = work.damage();
        boolean running = running();
        boolean wasPermitted = operatingPermission;
        boolean manualSandbox = manualSandbox();
        double headroom = fluid.water() - NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, grade));
        operation.tick(running, hazards.enabled(), manualSandbox, headroom, fluid.pressureForControl(), fluid.heatTransferLimit());
        if (running && operation.advanced()) {
            if (operation.risk() == NuclearOperation.FULL) {
                operation.emergency(NuclearOperation.Trip.INSTABILITY, tick);
                stopWork();
            } else if (!manualSandbox && headroom < 0) {
                operation.emergency(NuclearOperation.Trip.COOLANT, tick);
                stopWork();
            } else if (!inventory.hasSpentRoom()) {
                work.stop();
                if (!operation.autoRefuel() || !manualSandbox && work.damage() > 0) {
                    stopWork();
                    operation.ended(NuclearOperation.Trip.SPENT_OUTPUT);
                }
            }
        }
        int output = operation.outputPercent();
        boolean producing = running() && output > 0;
        work.step(true, fluid.water(), output, manualSandbox);
        fluid.exchangeHeat(work.heatJoules());
        int spent = remaining - work.remainingWork();
        operation.recordWork(spent);
        if (producing) fuelMeter.sample(grade, spent);
        else fuelMeter.idle();
        sampledWork += spent;
        sampledHeat += work.heatJoules();
        sampledTicks++;
        if (operatingPermission && (hasFailed() || !manualSandbox && work.damage() > priorDamage
            || running && !running() && (!operation.autoRefuel() || !manualSandbox && work.damage() > 0))) {
            stopWork();
            operation.ended(work.damage() > priorDamage ? NuclearOperation.Trip.COOLANT : NuclearOperation.Trip.CHARGE_COMPLETE);
        }
        if (wasPermitted && !operatingPermission) recordShutdown(grade);
        if (work.pendingSpent()) serviceFuel(tick);
        updateFuelWait(grade);
        if (prior != NuclearReactorState.FAILED && hasFailed() && level instanceof ServerLevel server) {
            NuclearHazards.recordFailure(server, binding, hazards);
        }
    }

    @Override
    public void afterFluidStep(double dt) {
        fluid.afterStep();
        if (level != null) operation.recordAlarms(level.getGameTime(), currentAlarms());
        markOperatingStateDirty();
        publish();
    }

    NuclearDisplayState display() { return display; }

    private NuclearDisplayState operatingDisplay(long tick) {
        if (!formed) return NuclearDisplayState.UNFORMED;
        if (!connected) return NuclearDisplayState.UNAVAILABLE;
        if (hasFailed()) return NuclearDisplayState.FAULT;
        if (operation.emergency()) return NuclearDisplayState.EMERGENCY;
        if (fuelWait != null) return switch (fuelWait) {
            case WAITING_FOR_FUEL -> NuclearDisplayState.WAITING_FOR_FUEL;
            case WAITING_FOR_OUTPUT -> NuclearDisplayState.BLOCKED;
            default -> NuclearDisplayState.WAITING_FOR_WATER;
        };
        return switch (work.state()) {
            case FAILED, DAMAGED -> NuclearDisplayState.FAULT;
            case RUNNING -> NuclearDisplayState.RUNNING;
            case COOLDOWN -> tick < stoppingUntil ? NuclearDisplayState.STOPPING : NuclearDisplayState.COOLDOWN;
            case OFF -> {
                if (work.pendingSpent()) yield NuclearDisplayState.BLOCKED;
                yield work.canStart(inputGrade(), fluid.water(), cooled(), manualSandbox())
                    ? NuclearDisplayState.READY : NuclearDisplayState.OFF;
            }
        };
    }

    private void publish() {
        if (!(level instanceof ServerLevel server)) return;
        publish(server.getGameTime(), false);
    }

    private void publish(long tick, boolean command) {
        if (!(level instanceof ServerLevel server)) return;
        var live = new NuclearReactorStatus(formed, connected, work.state(), work.remainingWork(),
            Math.clamp(fluid.shellKelvin(), 0, NuclearReactorStatus.MAX_SHELL_K), fluid.water(), fluid.steamRate(), work.damage());
        boolean sample = live.available() && (lastTelemetry == Long.MIN_VALUE || tick - lastTelemetry >= NuclearReactorStatus.TELEMETRY_INTERVAL);
        var displayNow = operatingDisplay(tick);
        boolean displayChanged = displayNow != display;
        display = displayNow;
        int activeHatches = connected ? (tick < hatchUntil[0] ? 1 : 0) | (tick < hatchUntil[1] ? 2 : 0) : 0;
        boolean hatchChanged = hatchMotion != activeHatches;
        hatchMotion = activeHatches;
        if (!sample && !command && !displayChanged && !hatchChanged && published.sameFlags(live)) return;
        if (sample) lastTelemetry = tick;
        var next = sample || command ? live : published.withFlags(live);
        var nextInstruments = connected ? sampleInstruments(tick, sample) : NuclearInstrumentation.OFFLINE;
        if (displayChanged || hatchChanged || !next.equals(published) || !nextInstruments.equals(instruments)) {
            published = next;
            instruments = nextInstruments;
            server.getChunkSource().blockChanged(worldPosition);
        }
    }

    private NuclearInstrumentation sampleInstruments(long tick, boolean sample) {
        int grade = activeGrade();
        boolean ready = !operatingPermission && !operation.emergency() && inventory.hasSpentRoom()
            && work.canStart(inputGrade(), fluid.water(), cooled(), manualSandbox());
        int flags = (fuelLoading() ? NuclearInstrumentation.FUEL_LOADING : 0)
            | (wasteExtraction() ? NuclearInstrumentation.WASTE_EXTRACTION : 0)
            | (inputGrade() > 0 ? NuclearInstrumentation.FUEL_PRESENT : 0)
            | (inventory.hasSpentRoom() ? NuclearInstrumentation.WASTE_ROOM : 0)
            | (waterReady() ? NuclearInstrumentation.WATER_READY : 0)
            | (ready ? NuclearInstrumentation.READY : 0) | (canReset() ? NuclearInstrumentation.CAN_RESET : 0)
            | (operation.emergency() ? NuclearInstrumentation.EMERGENCY : 0)
            | (fluid.steamRate() > 0 ? NuclearInstrumentation.STEAM_FLOWING : 0)
            | (operation.autoRefuel() ? NuclearInstrumentation.AUTO_REFUEL : 0)
            | (operatingPermission ? NuclearInstrumentation.OPERATING_PERMISSION : 0)
            | (ElnConfig.nuclearSandbox() ? NuclearInstrumentation.SANDBOX_ENABLED : 0);
        int alarms = currentAlarms();
        operation.recordAlarms(tick, alarms);
        boolean running = work.state() == NuclearReactorState.RUNNING;
        int centiWork = running ? instruments.work() : 0;
        var generation = instruments.generation();
        int thermal = generation.actualThermal();
        if (sample) {
            if (running && sampledTicks > 0) centiWork = sampledWork * 100 / sampledTicks;
            thermal = sampledTicks == 0 ? 0 : sampledHeat * 20 / sampledTicks;
            sampledWork = 0;
            sampledHeat = 0;
            sampledTicks = 0;
        }
        generation = NuclearGeneration.sample(this, fluid, operation, grade,
            NuclearReactorWork.ratedWorkPerTick(grade) * NuclearReactorWork.joulesPerWork(
                work.charge().isPresent() ? work.upgradedCharge() : industrialSteamCircuit()) * 20, thermal, running);
        int fresh = inventory.getItem(NuclearReactorInventory.FUEL).getCount();
        long queuedTicks = (long) fresh * ElnConfig.reactorFuelDurationTicks();
        int remaining = work.remainingWork();
        var fuel = new NuclearFuelTelemetry(work.capacity(), fresh, inventory.getItem(NuclearReactorInventory.SPENT).getCount(),
            inventory.spentCapacity(), work.pendingSpent(),
            running ? fuelMeter.remainingSeconds(grade, remaining, 0) : -1,
            running ? fuelMeter.remainingSeconds(grade, remaining, queuedTicks) : -1,
            work.completedCycles(), operation.lastRefuelTick(), operation.lastRefuelGrade());
        return new NuclearInstrumentation(true, fuelWait == null ? operation.mode(work.state(), ready, tick) : fuelWait,
            operation.selected(), operation.trip(),
            operation.demand(), operation.limit(), centiWork, NuclearReactorWork.ratedWorkPerTick(grade) * 100,
            operation.positions(), operation.targets(), grade,
            work.remainingWork(), quantize(fluid.water(), 100), quantize(fluid.shellKelvin(), 1),
            quantize(fluid.steamBar(), 100), quantize(fluid.steamRate(), 100), quantize(fluid.coolantRate(), 1000),
            100 - operation.risk(), work.damage(), alarms, operation.acknowledged(), flags, operation.auxiliary(), operation.auxiliarySignal(),
            operation.generatedWork(), new NuclearDiagnostics(resetBlocks(tick),
                Math.ceilDiv(work.residualWork(), NuclearReactorWork.COOLDOWN_STEP), operation.holdTicks(tick),
                quantize(NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, grade)), 100),
                fluid.inletConnected(), fluid.outletConnected(), operation.automaticLimit(), operation.history()), fuel,
            sandbox.stage(), sandbox.percent(), sandbox.intensity(), NuclearSandbox.enabledEffects(), generation);
    }

    private static int quantize(double value, int scale) {
        return (int) Math.round(Math.clamp(value * scale, 0, Integer.MAX_VALUE));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("display_state", display.key());
        NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, published).result().ifPresent(encoded -> {
            if (encoded instanceof CompoundTag status) {
                status.put("operator_readings", instruments.write());
                status.putInt("hatches", hatchMotion);
            }
            tag.put("status", encoded);
        });
        if (breachedHousing) tag.putBoolean("breached_housing", true);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        display = NuclearDisplayState.read(input.getStringOr("display_state", "unavailable"));
        var wireStatus = input.read("status", CompoundTag.CODEC).orElseGet(CompoundTag::new);
        instruments = wireStatus.getCompound("operator_readings").map(NuclearInstrumentation::read)
            .orElse(NuclearInstrumentation.OFFLINE);
        hatchMotion = wireStatus.getIntOr("hatches", 0);
        breachedHousing = input.getBooleanOr("breached_housing", false);
        published = input.read("status", NuclearReactorStatus.CODEC)
            .orElseGet(() -> NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag saved = work.save();
        if (fuelWait != null) saved.putString("fuel_wait", fuelWait.name());
        saved.putBoolean("formed", formed);
        if (binding != null) {
            NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).result()
                .ifPresent(tag -> saved.put("binding", tag));
        }
        output.store("operator", CompoundTag.CODEC, operation.save());
        if (!lastShutdown.isEmpty()) output.store("last_shutdown", CompoundTag.CODEC, lastShutdown);
        if (sandbox.stage() != NuclearSandboxSequence.Stage.NORMAL) output.store("sandbox_sequence", CompoundTag.CODEC, sandbox.save());
        if (sandboxDamage) {
            output.putBoolean("sandbox_damage", true);
            if (breachedHousing) output.putBoolean("breached_housing", true);
            output.putInt("sandbox_blocks_removed", sandboxBlocksRemoved);
            if (!sandboxReceipt.isEmpty()) output.store("sandbox_receipt", CompoundTag.CODEC, sandboxReceipt);
        }
        output.store("nuclear", CompoundTag.CODEC, saved);
        if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
        output.store("fuel", ItemStack.OPTIONAL_CODEC, inventory.getItem(NuclearReactorInventory.FUEL));
        output.store("spent", ItemStack.OPTIONAL_CODEC, inventory.getItem(NuclearReactorInventory.SPENT));
        output.store("reactor_vessel", CompoundTag.CODEC, fluid.save());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        CompoundTag saved = input.read("nuclear", CompoundTag.CODEC).orElse(null);
        operatingPermission = false;
        fuelWait = null;
        fuelMeter.idle();
        work = NuclearReactorWork.load(saved);
        fluid.setIndustrial(work.upgradedCharge());
        operation = NuclearOperation.load(input.read("operator", CompoundTag.CODEC).orElse(null));
        var address = saved == null ? null : saved.get("binding");
        binding = address == null ? null : NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, address).result()
            .filter(b -> worldPosition.equals(b.position())).orElse(null);
        formed = binding != null && saved.getBooleanOr("formed", false);
        display = formed ? NuclearDisplayState.UNAVAILABLE : NuclearDisplayState.UNFORMED;
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        inventory.setItem(NuclearReactorInventory.FUEL, input.read("fuel", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        inventory.setItem(NuclearReactorInventory.SPENT, input.read("spent", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY));
        input.read("reactor_vessel", CompoundTag.CODEC).ifPresent(fluid::load);
        lastShutdown = input.read("last_shutdown", CompoundTag.CODEC).orElseGet(CompoundTag::new);
        sandboxDamage = hasFailed() && input.getBooleanOr("sandbox_damage", false);
        breachedHousing = sandboxDamage && input.getBooleanOr("breached_housing", false);
        sandbox = NuclearSandboxSequence.load(input.read("sandbox_sequence", CompoundTag.CODEC).orElseGet(CompoundTag::new), sandboxDamage);
        sandboxReceipt = input.read("sandbox_receipt", CompoundTag.CODEC).orElseGet(CompoundTag::new);
        sandboxBlocksRemoved = Math.clamp(input.getIntOr("sandbox_blocks_removed", 0), 0, NuclearSandbox.MAX_BLOCKS);
        if (saved != null && (NuclearReactorState.RUNNING.name().equals(saved.getStringOr("state", ""))
            || saved.contains("fuel_wait")) && !hasFailed() && !operation.emergency()) {
            operation.ended(NuclearOperation.Trip.WORLD_RELOADED);
            recordShutdown(activeGrade());
        }
    }
}
