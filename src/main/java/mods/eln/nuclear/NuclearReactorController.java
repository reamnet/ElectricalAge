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
import mods.eln.sim.Ambient;
import mods.eln.sim.fluid.FluidDevice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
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
    private NuclearReactorBinding binding;
    private UUID owner;
    private NuclearReactorWork work = new NuclearReactorWork();
    private NuclearOperation operation = new NuclearOperation();
    private NuclearInstrumentation instruments = NuclearInstrumentation.OFFLINE;
    private int sampledWork;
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
        ports = fluid.ports(footprint);
    }

    public NuclearReactorFootprint footprint() { return footprint; }
    public NuclearReactorBinding binding() { return binding; }
    public NuclearReactorInventory inventory() { return inventory; }
    public NuclearReactorStatus status() { return published; }
    NuclearInstrumentation instruments() { return instruments; }
    boolean fuelLoading() { return operation.fuelLoading(); }
    boolean wasteExtraction() { return operation.wasteExtraction(); }

    void form(NuclearReactorBinding identity, UUID placer) {
        if (formed || binding != null) throw new IllegalStateException("Controller already bound");
        binding = identity;
        owner = placer;
        formed = true;
        setChanged();
    }

    boolean claims(BlockPos position) {
        return formed && binding != null && !isRemoved() && footprint.cells().contains(position);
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

    void serverTick() {
        if (formed && !connected) validateStructure();
        publish();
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
        var wasRunning = work.state() == NuclearReactorState.RUNNING;
        work.stop();
        operation.suspend();
        detach();
        if (wasRunning) markOperatingStateDirty();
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
        suspend();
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
        boolean accepted = switch (command) {
            case START -> start(advanced);
            case STOP -> {
                if (work.state() == NuclearReactorState.RUNNING) {
                    stoppingUntil = tick + 12;
                }
                operation.stop(tick);
                work.stop();
                yield true;
            }
            case MANUAL -> operation.select(NuclearOperation.Mode.MANUAL);
            case AUTOMATIC -> operation.select(NuclearOperation.Mode.AUTOMATIC);
            case DEMAND -> operation.demand(value);
            case LIMIT -> operation.limit(value);
            case AUXILIARY -> operation.auxiliary(value);
            case TOGGLE_FUEL -> operation.toggleFuel();
            case TOGGLE_WASTE -> operation.toggleWaste();
            case BANK_A, BANK_B, BANK_C, BANK_D, MASTER -> operation.target(command.bank(), value);
            case HOLD -> operation.hold();
            case AZ5 -> {
                work.stop();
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
            case LAMP_TEST -> false;
        };
        if (accepted) {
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
        if (operation.emergency() || (advanced || operation.advanced()) && !inventory.hasSpentRoom()) return false;
        switch (work.start(inputGrade(), fluid.water(), cooled())) {
            case REJECTED -> { return false; }
            case RESUMED -> { }
            case CONSUME_ASSEMBLY -> inventory.removeItem(NuclearReactorInventory.FUEL, 1);
        }
        if (advanced && operation.selected() == NuclearOperation.Mode.AUTOMATIC)
            operation.select(NuclearOperation.Mode.AUTOMATIC);
        operation.started();
        return true;
    }

    private int inputGrade() {
        return fuelLoading() ? NuclearReactorInventory.fuelGrade(inventory.getItem(NuclearReactorInventory.FUEL)) : 0;
    }

    private int activeGrade() {
        return work.charge().map(NuclearActiveCharge::grade).orElseGet(this::inputGrade);
    }

    private boolean cooled() { return fluid.shellKelvin() <= NuclearReactorFluid.REARM_K; }

    private boolean canReset() {
        return (operation.emergency() || work.damage() > 0) && !hasFailed() && work.residualWork() == 0 && cooled()
            && work.state() != NuclearReactorState.RUNNING && waterReady() && operation.risk() < 35
            && level != null && operation.settled(level.getGameTime());
    }

    private boolean waterReady() { return fluid.water() >= NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, activeGrade())); }

    private int currentAlarms() {
        return operation.alarms(waterReady(), activeGrade() > 0, !work.pendingSpent() && inventory.hasSpentRoom(), work.damage() > 0);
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
        work.stop();
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() { suspend(); }

    @Override
    public Object fluidLevel() { return Dimensions.id(level); }

    @Override
    public long fluidPos() { return worldPosition.asLong(); }

    @Override
    public List<FluidPort> fluidPorts() { return connected ? ports : List.of(); }

    @Override
    public List<Link> fluidLinks() { return connected ? fluid.links() : List.of(); }

    @Override
    public void beforeFluidStep(double dt) {
        fluid.beforeStep(dt);
        var prior = work.state();
        var hazards = ElnConfig.nuclearHazards();
        int grade = activeGrade();
        int remaining = work.remainingWork();
        boolean running = prior == NuclearReactorState.RUNNING;
        double headroom = fluid.water() - NuclearReactorWork.minimumWater(Math.max(NuclearGrade.BASE, grade));
        operation.tick(running, hazards.enabled(), headroom, fluid.steamBar());
        if (running && operation.advanced()) {
            if (operation.risk() == NuclearOperation.FULL) {
                operation.emergency(NuclearOperation.Trip.INSTABILITY, level.getGameTime());
                work.failFromInstability();
            } else if (headroom < 0) {
                operation.emergency(NuclearOperation.Trip.COOLANT, level.getGameTime());
                work.stop();
            } else if (!inventory.hasSpentRoom()) {
                operation.ended(NuclearOperation.Trip.SPENT_OUTPUT);
                work.stop();
            }
        }
        fluid.exchangeHeat(work.step(true, fluid.water(), operation.outputPercent()));
        if (running && work.state() != NuclearReactorState.RUNNING && !operation.emergency()) {
            operation.ended(work.pendingSpent() ? NuclearOperation.Trip.CHARGE_COMPLETE : NuclearOperation.Trip.COOLANT);
        }
        int spent = remaining - work.remainingWork();
        operation.recordWork(spent);
        sampledWork += spent;
        sampledTicks++;
        if (prior != NuclearReactorState.FAILED && hasFailed() && level instanceof ServerLevel server) {
            NuclearHazards.recordFailure(server, binding, hazards);
        }
        if (work.pendingSpent() && inventory.acceptSpent()) work.acknowledgeSpent();
    }

    @Override
    public void afterFluidStep(double dt) {
        fluid.afterStep();
        markOperatingStateDirty();
        publish();
    }

    NuclearDisplayState display() { return display; }

    private NuclearDisplayState operatingDisplay(long tick) {
        if (!formed) return NuclearDisplayState.UNFORMED;
        if (!connected) return NuclearDisplayState.UNAVAILABLE;
        if (operation.emergency()) return NuclearDisplayState.EMERGENCY;
        return switch (work.state()) {
            case FAILED, DAMAGED -> NuclearDisplayState.FAULT;
            case RUNNING -> NuclearDisplayState.RUNNING;
            case COOLDOWN -> tick < stoppingUntil ? NuclearDisplayState.STOPPING : NuclearDisplayState.COOLDOWN;
            case OFF -> {
                if (work.pendingSpent()) yield NuclearDisplayState.BLOCKED;
                yield work.canStart(inputGrade(), fluid.water(), cooled())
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
        var next = sample ? live : published.withFlags(live);
        var nextInstruments = connected ? sampleInstruments(tick, sample) : NuclearInstrumentation.OFFLINE;
        if (displayChanged || hatchChanged || !next.equals(published) || !nextInstruments.equals(instruments)) {
            published = next;
            instruments = nextInstruments;
            server.getChunkSource().blockChanged(worldPosition);
        }
    }

    private NuclearInstrumentation sampleInstruments(long tick, boolean sample) {
        int grade = activeGrade();
        boolean ready = !operation.emergency() && inventory.hasSpentRoom() && work.canStart(inputGrade(), fluid.water(), cooled());
        int flags = (fuelLoading() ? NuclearInstrumentation.FUEL_LOADING : 0)
            | (wasteExtraction() ? NuclearInstrumentation.WASTE_EXTRACTION : 0)
            | (inputGrade() > 0 ? NuclearInstrumentation.FUEL_PRESENT : 0)
            | (inventory.hasSpentRoom() ? NuclearInstrumentation.WASTE_ROOM : 0)
            | (waterReady() ? NuclearInstrumentation.WATER_READY : 0)
            | (ready ? NuclearInstrumentation.READY : 0) | (canReset() ? NuclearInstrumentation.CAN_RESET : 0)
            | (operation.emergency() ? NuclearInstrumentation.EMERGENCY : 0)
            | (fluid.steamRate() > 0 ? NuclearInstrumentation.STEAM_FLOWING : 0);
        int alarms = currentAlarms();
        boolean running = work.state() == NuclearReactorState.RUNNING;
        int centiWork = running ? instruments.work() : 0;
        if (sample) {
            if (running && sampledTicks > 0) centiWork = sampledWork * 100 / sampledTicks;
            sampledWork = 0;
            sampledTicks = 0;
        }
        return new NuclearInstrumentation(true, operation.mode(work.state(), ready, tick), operation.selected(), operation.trip(),
            operation.demand(), operation.limit(), centiWork, grade * 400, operation.positions(), operation.targets(), grade,
            work.remainingWork(), quantize(fluid.water(), 100), quantize(fluid.shellKelvin(), 1),
            quantize(fluid.steamBar(), 100), quantize(fluid.steamRate(), 100), quantize(fluid.coolantRate(), 1000),
            100 - operation.risk(), alarms, operation.acknowledged(), flags, operation.auxiliary(), operation.auxiliarySignal(),
            operation.generatedWork());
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
        published = input.read("status", NuclearReactorStatus.CODEC)
            .orElseGet(() -> NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        CompoundTag saved = work.save();
        saved.putBoolean("formed", formed);
        if (binding != null) {
            NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, binding).result()
                .ifPresent(tag -> saved.put("binding", tag));
        }
        output.store("operator", CompoundTag.CODEC, operation.save());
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
        work = NuclearReactorWork.load(saved);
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
    }
}
