package mods.eln.nuclear;

import mods.eln.nuclear.layout.BoardLayout.Control;
import mods.eln.sound.ElnSounds;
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
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;
import java.util.List;

public final class NuclearBoardEntity extends BlockEntity {
    private UUID identity;
    private UUID installer;
    private NuclearReactorBinding target;
    private NuclearReactorBinding fluidModule;
    private NuclearFluidModule.Readings fluidReadings = NuclearFluidModule.Readings.OFFLINE;
    private boolean dismantling;
    private boolean lampTest;
    private long lampUntil;
    private int pressed = -1;
    private int pressSerial;
    private NuclearInstrumentation instruments = NuclearInstrumentation.OFFLINE;
    private NuclearPanelEntity.Link link = NuclearPanelEntity.Link.UNLINKED;
    private final NuclearEquipmentLinks equipment = new NuclearEquipmentLinks();
    private List<NuclearEquipmentLinks.Reading> equipmentReadings = NuclearEquipmentLinks.readReadings(new CompoundTag());

    NuclearBoardEntity(BlockPos pos, BlockState state) { super(NuclearBoardContent.ENTITY.get(), pos, state); }

    NuclearBoardContent.Device device() { return ((NuclearBoardBlock) getBlockState().getBlock()).device; }
    mods.eln.misc.Direction front() { return NuclearGeometry.front(getBlockState()); }
    int cell() { return getBlockState().getValue(((NuclearBoardBlock) getBlockState().getBlock()).cellProperty()); }
    boolean root() { return cell() == NuclearBoardGeometry.ORIGIN; }
    BlockPos rootPos() { return NuclearBoardGeometry.origin(worldPosition, front(), cell()); }
    NuclearReactorBinding target() { return target; }
    NuclearInstrumentation instruments() { return instruments; }
    NuclearPanelEntity.Link link() { return link; }
    NuclearEquipmentLinks equipment() { return equipment; }
    List<NuclearEquipmentLinks.Reading> equipmentReadings() { return equipmentReadings; }
    boolean lampTest() { return lampTest; }
    int pressed() { return pressed; }
    int pressSerial() { return pressSerial; }

    void install(UUID id, UUID player) {
        if (identity != null) throw new IllegalStateException("Already installed");
        identity = id;
        installer = player;
        setChanged();
    }

    NuclearBoardEntity controller(ServerLevel server) {
        if (identity == null || isRemoved()) return null;
        return NuclearReactorController.loadedEntity(server, rootPos()) instanceof NuclearBoardEntity owner
            && owns(owner) && owner.root() ? owner : null;
    }

    boolean awaitingController(ServerLevel server) {
        return !root() && identity != null && !NuclearReactorController.isLoaded(server, rootPos());
    }

    private boolean owns(NuclearBoardEntity part) {
        return identity != null && identity.equals(part.identity) && device() == part.device() && front() == part.front();
    }

    private NuclearReactorFootprint.Recognition recognize(ServerLevel server) {
        boolean unloaded = false;
        for (int cell : NuclearBoardItem.cells(device())) {
            var pos = NuclearBoardGeometry.at(worldPosition, front(), cell);
            if (!NuclearReactorController.isLoaded(server, pos)) {
                unloaded = true;
                continue;
            }
            if (!(NuclearReactorController.loadedEntity(server, pos) instanceof NuclearBoardEntity part)
                || !owns(part) || part.cell() != cell || NuclearBoardGeometry.floor(cell) && !NuclearBoardItem.supported(server, pos)) {
                return NuclearReactorFootprint.Recognition.INVALID;
            }
        }
        return unloaded ? NuclearReactorFootprint.Recognition.SUSPENDED : NuclearReactorFootprint.Recognition.FORMED;
    }

    boolean isAvailable(ServerLevel server) {
        return root() && !dismantling && controller(server) == this
            && recognize(server) == NuclearReactorFootprint.Recognition.FORMED;
    }

    boolean access(ServerPlayer player, BlockPos access) {
        var server = player.level();
        return level == server && !player.isSpectator() && NuclearReactorMenu.nearAccess(player, access)
            && NuclearReactorController.loadedEntity(server, access) instanceof NuclearBoardEntity part
            && owns(part) && part.rootPos().equals(worldPosition) && isAvailable(server);
    }

    boolean canManage(ServerPlayer player, BlockPos access) {
        return access(player, access) && (player.getUUID().equals(installer)
            || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    NuclearReactorController operator(ServerPlayer player, BlockPos access) {
        if (!access(player, access)) return null;
        return operatorAtDistance(player);
    }

    NuclearReactorController operatorAtDistance(ServerPlayer player) {
        if (level != player.level() || player.isSpectator()) return null;
        var reactor = NuclearReactorControls.linked(player.level(), worldPosition, target);
        return reactor != null && reactor.authorized(player) && reactor.status().available() ? reactor : null;
    }

    Component feedback() {
        return target == null ? link.text() : Component.translatable("eln.nuclear.link.report", link.text(), NuclearPanelItem.address(target));
    }

    void bind(NuclearReactorBinding binding) {
        if (!java.util.Objects.equals(binding, target)) {
            equipment.clear();
            fluidModule = null;
            fluidReadings = NuclearFluidModule.Readings.OFFLINE;
        }
        target = binding;
        setChanged();
        serverTick();
        changed();
    }

    NuclearFluidModule.Readings fluidReadings() { return fluidReadings; }
    boolean hasFluidModule() { return fluidModule != null; }

    NuclearFluidModule fluidModule(ServerLevel server) {
        return NuclearFluidModule.resolve(server, worldPosition, fluidModule);
    }

    void bindFluidModule(NuclearReactorBinding module) {
        fluidModule = module;
        setChanged();
        if (level instanceof ServerLevel server) refreshFluidModule(server,
            NuclearReactorControls.linked(server, worldPosition, target));
        changed();
    }

    void refreshFluidModule(ServerLevel server, NuclearReactorController reactor) {
        var module = fluidModule(server);
        var next = module == null || reactor == null ? NuclearFluidModule.Readings.OFFLINE : module.sample(server, reactor);
        if (!next.equals(fluidReadings)) {
            fluidReadings = next;
            changed();
        }
    }

    void equipmentChanged() {
        setChanged();
        refreshEquipment((ServerLevel) level, NuclearReactorControls.linked((ServerLevel) level, worldPosition, target));
    }

    private void refreshEquipment(ServerLevel server, NuclearReactorController reactor) {
        var readings = equipment.sample(server, reactor);
        if (!equipmentReadings.equals(readings)) {
            equipmentReadings = readings;
            changed();
        }
    }

    void serverTick() {
        if (!(level instanceof ServerLevel server) || identity == null || dismantling) return;
        if (!root()) {
            if (NuclearReactorController.isLoaded(server, rootPos()) && controller(server) == null) erase(server, worldPosition);
            return;
        }
        var structure = recognize(server);
        if (structure == NuclearReactorFootprint.Recognition.INVALID) {
            dismantle(null, true);
            return;
        }
        var reactor = structure == NuclearReactorFootprint.Recognition.FORMED
            ? NuclearReactorControls.linked(server, worldPosition, target) : null;
        var next = reactor == null ? NuclearInstrumentation.OFFLINE : reactor.instruments();
        if (device().board() && server.getGameTime() % NuclearReactorStatus.TELEMETRY_INTERVAL == 0) {
            equipment.tickAutomatic(server, reactor);
            refreshEquipment(server, reactor);
            refreshFluidModule(server, reactor);
        }
        NuclearPanelEntity.Link nextLink;
        if (target == null) nextLink = NuclearPanelEntity.Link.UNLINKED;
        else if (!target.dimension().equals(server.dimension().identifier())) nextLink = NuclearPanelEntity.Link.WRONG_DIMENSION;
        else if (target.position().distSqr(worldPosition) > NuclearReactorControls.MAX_LINK_DISTANCE
            * NuclearReactorControls.MAX_LINK_DISTANCE) nextLink = NuclearPanelEntity.Link.OUT_OF_RANGE;
        else nextLink = next.available() ? NuclearPanelEntity.Link.LINKED : NuclearPanelEntity.Link.UNAVAILABLE;
        if (lampTest && server.getGameTime() >= lampUntil) {
            lampTest = false;
            changed();
        }
        int audible = NuclearOperation.bit(NuclearOperation.Alarm.CRITICAL) | NuclearOperation.bit(NuclearOperation.Alarm.EMERGENCY)
            | NuclearOperation.bit(NuclearOperation.Alarm.FAULT);
        if ((device().board() || device() == NuclearBoardContent.Device.ALARMS)
            && (next.alarms() & ~instruments.alarms() & ~next.acknowledged() & audible) != 0) {
            server.playSound(null, worldPosition, ElnSounds.event("eln:nuclear_control_alarm"), SoundSource.BLOCKS, .65f, 1);
        }
        if (next.equals(instruments) && nextLink == link) return;
        boolean signalChanged = instruments.auxiliarySignal() != next.auxiliarySignal();
        instruments = next;
        link = nextLink;
        if (device().board() && signalChanged) server.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        changed();
    }

    void press(ServerPlayer player, BlockPos access, Control control) {
        if (control.wing()) {
            var result = pressWing(player, access, control);
            if (result != NuclearCommandFeedback.ACCEPTED) player.sendOverlayMessage(result.text());
            return;
        }
        var reactor = operator(player, access);
        var feedback = NuclearCommandFeedback.UNAUTHORIZED;
        boolean accepted = false;
        if (control == Control.LAMP_TEST && canManage(player, access)) {
            lampTest = true;
            lampUntil = player.level().getGameTime() + 30;
            accepted = true;
        } else if (reactor != null) {
            var command = switch (control) {
                case START -> NuclearOperatorCommand.START;
                case STOP -> NuclearOperatorCommand.STOP;
                case MANUAL -> NuclearOperatorCommand.MANUAL;
                case AUTOMATIC -> NuclearOperatorCommand.AUTOMATIC;
                case DEMAND_DOWN, DEMAND_UP -> NuclearOperatorCommand.DEMAND;
                case LIMIT_DOWN, LIMIT_UP -> NuclearOperatorCommand.LIMIT;
                case FUEL -> NuclearOperatorCommand.TOGGLE_FUEL;
                case WASTE -> NuclearOperatorCommand.TOGGLE_WASTE;
                case A_UP, A_DOWN -> NuclearOperatorCommand.BANK_A;
                case B_UP, B_DOWN -> NuclearOperatorCommand.BANK_B;
                case C_UP, C_DOWN -> NuclearOperatorCommand.BANK_C;
                case D_UP, D_DOWN -> NuclearOperatorCommand.BANK_D;
                case MASTER_UP, MASTER_DOWN -> NuclearOperatorCommand.MASTER;
                case HOLD -> NuclearOperatorCommand.HOLD;
                case AZ5 -> NuclearOperatorCommand.AZ5;
                case RESET -> NuclearOperatorCommand.RESET;
                case ACK -> NuclearOperatorCommand.ACKNOWLEDGE;
                default -> null;
            };
            if (command != null) {
                var readings = reactor.instruments();
                int value = switch (control) {
                    case DEMAND_DOWN -> Math.max(0, readings.demand() - 10);
                    case DEMAND_UP -> Math.min(100, readings.demand() + 10);
                    case LIMIT_DOWN -> Math.max(0, readings.limit() - 10);
                    case LIMIT_UP -> Math.min(100, readings.limit() + 10);
                    case A_UP, B_UP, C_UP, D_UP -> Math.max(0, readings.target(command.bank()) - 10);
                    case A_DOWN, B_DOWN, C_DOWN, D_DOWN -> Math.min(100, readings.target(command.bank()) + 10);
                    default -> 0;
                };
                if (NuclearReactorControls.tryOperatorAction(player, command)) {
                    accepted = switch (control) {
                        case MASTER_UP -> reactor.nudgeBankGroup(-10);
                        case MASTER_DOWN -> reactor.nudgeBankGroup(10);
                        default -> reactor.apply(command, value, true);
                    };
                    if (!accepted) feedback = reactor.rejection(command);
                } else feedback = NuclearCommandFeedback.RATE_LIMIT;
            }
        }
        if (!accepted) {
            player.sendOverlayMessage(reactor == null && link != NuclearPanelEntity.Link.LINKED ? feedback()
                : feedback.text());
            return;
        }
        animatePress(player, access, control);
    }

    NuclearCommandFeedback pressWing(ServerPlayer player, BlockPos access, Control control) {
        if (!device().main() || !control.wing()) return NuclearCommandFeedback.UNSUPPORTED;
        var reactor = operator(player, access);
        if (reactor == null) return link == NuclearPanelEntity.Link.LINKED
            ? NuclearCommandFeedback.UNAUTHORIZED : NuclearCommandFeedback.UNAVAILABLE;
        if (!NuclearEquipmentLinks.canControlAt(player, access)) return NuclearCommandFeedback.UNAUTHORIZED;
        var result = NuclearConsoleWings.apply(player, this, access, reactor, control);
        if (result == NuclearCommandFeedback.ACCEPTED) animatePress(player, access, control);
        return result;
    }

    private void animatePress(ServerPlayer player, BlockPos access, Control control) {
        pressSerial++;
        pressed = control.ordinal();
        player.level().playSound(null, access, ElnSounds.event("eln:nuclear_control_click"), SoundSource.BLOCKS, .55f, 1);
        serverTick();
        changed();
    }

    void dismantle(BlockPos inProgress, boolean refund) {
        if (!(level instanceof ServerLevel server) || dismantling || identity == null || !root()) return;
        dismantling = true;
        if (refund) Block.popResource(server, worldPosition, NuclearBoardContent.item(device()).toStack());
        for (int cell : NuclearBoardItem.cells(device())) {
            var pos = NuclearBoardGeometry.at(worldPosition, front(), cell);
            if (!pos.equals(inProgress) && NuclearReactorController.loadedEntity(server, pos) instanceof NuclearBoardEntity part
                && owns(part)) erase(server, pos);
        }
    }

    private static void erase(ServerLevel server, BlockPos pos) {
        server.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || server.restoringBlockSnapshots || dismantling || identity == null) return;
        var owner = root() ? this : controller(server);
        if (owner != null) owner.dismantle(pos, true);
    }

    private void changed() {
        if (level instanceof ServerLevel server) server.getChunkSource().blockChanged(worldPosition);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (identity != null) output.store("identity", UUIDUtil.CODEC, identity);
        if (installer != null) output.store("installer", UUIDUtil.CODEC, installer);
        if (target != null) output.store("target", NuclearReactorBinding.CODEC, target);
        if (fluidModule != null) output.store("fluid_module", NuclearReactorBinding.CODEC, fluidModule);
        var linked = equipment.save();
        if (!linked.isEmpty()) output.store("equipment", CompoundTag.CODEC, linked);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        identity = input.read("identity", UUIDUtil.CODEC).orElse(null);
        installer = input.read("installer", UUIDUtil.CODEC).orElse(null);
        target = input.read("target", NuclearReactorBinding.CODEC).orElse(null);
        fluidModule = input.read("fluid_module", NuclearReactorBinding.CODEC).orElse(null);
        equipment.load(input.read("equipment", CompoundTag.CODEC).orElseGet(CompoundTag::new), worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        if (!root()) return tag;
        if (target != null) NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, target).result()
            .ifPresent(value -> tag.put("target", value));
        tag.putString("link", link.key);
        tag.put("readings", instruments.write());
        if (device().board()) {
            tag.put("equipment_readings", NuclearEquipmentLinks.writeReadings(equipmentReadings));
            tag.put("fluid_readings", fluidReadings.write());
            if (fluidModule != null) tag.store("fluid_module", NuclearReactorBinding.CODEC, fluidModule);
        }
        tag.putBoolean("lamp_test", lampTest);
        tag.putInt("pressed", pressed);
        tag.putInt("press_serial", pressSerial);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) { handleUpdateTag(input); }

    @Override
    public void handleUpdateTag(ValueInput input) {
        target = input.read("target", NuclearReactorBinding.CODEC).orElse(null);
        link = NuclearPanelEntity.Link.read(input.getStringOr("link", "unlinked"));
        instruments = input.read("readings", CompoundTag.CODEC).map(NuclearInstrumentation::read).orElse(NuclearInstrumentation.OFFLINE);
        fluidModule = input.read("fluid_module", NuclearReactorBinding.CODEC).orElse(null);
        fluidReadings = input.read("fluid_readings", CompoundTag.CODEC).map(NuclearFluidModule.Readings::read)
            .orElse(NuclearFluidModule.Readings.OFFLINE);
        equipmentReadings = NuclearEquipmentLinks.readReadings(input.read("equipment_readings", CompoundTag.CODEC)
            .orElseGet(CompoundTag::new));
        lampTest = input.getBooleanOr("lamp_test", false);
        pressed = input.getIntOr("pressed", -1);
        pressSerial = input.getIntOr("press_serial", 0);
    }
}
