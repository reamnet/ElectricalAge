package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;
import java.util.UUID;

public final class NuclearFluidModule extends BlockEntity {
    static final List<NuclearEquipmentLinks.Role> ROLES = List.of(NuclearEquipmentLinks.Role.INLET, NuclearEquipmentLinks.Role.OUTLET);
    static final int OPEN = 101, CLOSED = 102, CHANNEL_COMMANDS = 103;
    static final int LOCAL_MODE = 206, REMOTE_MODE = 207, LINK_INLET = 208, LINK_OUTLET = 209,
        UNLINK_INLET = 210, UNLINK_OUTLET = 211, LINK_MODULE = 212, UNLINK_MODULE = 213;

    record Valve(NuclearEquipmentLinks.Status status, int setting, boolean open, int actual, int gramsPerSecond) {
        static final Valve EMPTY = new Valve(NuclearEquipmentLinks.Status.UNLINKED, 100, false, 0, 0);
        int requested() { return open ? setting : 0; }
        boolean adjustable() { return status == NuclearEquipmentLinks.Status.READY; }
        boolean available() { return status != NuclearEquipmentLinks.Status.UNLINKED && status != NuclearEquipmentLinks.Status.UNAVAILABLE; }
        boolean connected() { return status == NuclearEquipmentLinks.Status.READY || status == NuclearEquipmentLinks.Status.EXTERNAL; }

        int[] write() { return new int[] { status.ordinal(), setting, open ? 1 : 0, actual, gramsPerSecond }; }
        static Valve read(int[] row) {
            if (row.length != 5 || row[0] < 0 || row[0] >= NuclearEquipmentLinks.Status.values().length) return EMPTY;
            return new Valve(NuclearEquipmentLinks.Status.values()[row[0]], row[1], row[2] != 0, row[3], row[4]);
        }
    }

    record Readings(boolean available, boolean remote, Valve inlet, Valve outlet) {
        static final Readings OFFLINE = new Readings(false, false, Valve.EMPTY, Valve.EMPTY);
        Valve valve(int channel) { return channel == 0 ? inlet : outlet; }
        CompoundTag write() {
            var tag = new CompoundTag();
            tag.putBoolean("available", available);
            tag.putBoolean("remote", remote);
            tag.putIntArray("inlet", inlet.write());
            tag.putIntArray("outlet", outlet.write());
            return tag;
        }
        static Readings read(CompoundTag tag) {
            return new Readings(tag.getBooleanOr("available", false), tag.getBooleanOr("remote", false),
                Valve.read(tag.getIntArray("inlet").orElse(new int[0])), Valve.read(tag.getIntArray("outlet").orElse(new int[0])));
        }
    }

    private UUID owner;
    private UUID identity;
    private final NuclearEquipmentLinks links = new NuclearEquipmentLinks();
    private final int[] settings = {100, 100};
    private final boolean[] open = new boolean[2];
    private boolean remote;
    private Readings readings = Readings.OFFLINE;

    NuclearFluidModule(BlockPos pos, BlockState state) {
        super(NuclearFluidModuleBlock.ENTITY.get(), pos, state);
    }

    void install(UUID player) {
        owner = player;
        identity = UUID.randomUUID();
        setChanged();
    }

    boolean accessible(ServerPlayer player) {
        return player.level() == level && !player.isSpectator() && !isRemoved()
            && NuclearReactorMenu.nearAccess(player, worldPosition)
            && NuclearReactorController.loadedEntity(player.level(), worldPosition) == this;
    }

    boolean authorized(ServerPlayer player) {
        return identity != null && player.level() == level && NuclearEquipmentLinks.canControlAt(player, worldPosition)
            && (player.getUUID().equals(owner) || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    public static NuclearReactorBinding capture(ServerPlayer player, BlockPos at) {
        if (!(NuclearReactorController.loadedEntity(player.level(), at) instanceof NuclearFluidModule module)
            || !module.authorized(player)) return null;
        return new NuclearReactorBinding(player.level().dimension().identifier(), at, module.identity);
    }

    public static CompoundTag inspect(ServerLevel world, BlockPos at) {
        return NuclearReactorController.loadedEntity(world, at) instanceof NuclearFluidModule module
            ? module.sample(world, null).write() : null;
    }

    static NuclearFluidModule resolve(ServerLevel world, BlockPos access, NuclearReactorBinding target) {
        if (target == null || !target.dimension().equals(world.dimension().identifier())
            || access.distSqr(target.position()) > 64 * 64) return null;
        return NuclearReactorController.loadedEntity(world, target.position()) instanceof NuclearFluidModule module
            && target.identity().equals(module.identity) ? module : null;
    }

    NuclearCommandFeedback pairValve(ServerPlayer player, NuclearEquipmentLinks.Role role, BlockPos position, Object picked) {
        if (!NuclearEquipmentLinks.valveRole(role) || !authorized(player)
            || NuclearReactorController.loadedEntity(player.level(), worldPosition) != this
            || !NuclearEquipmentLinks.canControlAt(player, position) || worldPosition.distSqr(position) > 64 * 64)
            return NuclearCommandFeedback.UNAUTHORIZED;
        var result = links.pairModuleValve(player.level(), role, position, picked);
        if (result == NuclearCommandFeedback.ACCEPTED) {
            int channel = ROLES.indexOf(role);
            int actual = links.valveReading(player.level(), null, role, 100, false).actual();
            settings[channel] = actual > 0 ? actual : 100;
            open[channel] = actual > 0;
            changed(player.level());
        }
        return result;
    }

    NuclearCommandFeedback command(ServerPlayer player, NuclearReactorController reactor, int action) {
        boolean fromBoard = reactor != null;
        if (!authorized(player) || !fromBoard && !accessible(player)) return NuclearCommandFeedback.UNAUTHORIZED;
        if (!NuclearReactorControls.tryOperatorAction(player, NuclearOperatorCommand.FLUID_ACTION)) return NuclearCommandFeedback.RATE_LIMIT;
        if (!fromBoard && (action == LOCAL_MODE || action == REMOTE_MODE)) {
            remote = action == REMOTE_MODE;
            changed(player.level());
            return NuclearCommandFeedback.ACCEPTED;
        }
        if (!fromBoard && action >= LINK_INLET && action <= UNLINK_OUTLET) {
            var role = ROLES.get((action - LINK_INLET) % 2);
            if (action < UNLINK_INLET) NuclearEquipmentLinks.arm(player, this, role);
            else {
                links.unlink(role);
                changed(player.level());
            }
            return NuclearCommandFeedback.ACCEPTED;
        }
        if (action < 0 || action >= LOCAL_MODE) return NuclearCommandFeedback.INVALID;
        if (remote != fromBoard) return remote ? NuclearCommandFeedback.FLUID_REMOTE : NuclearCommandFeedback.FLUID_LOCAL;
        int channel = action / CHANNEL_COMMANDS;
        int option = action % CHANNEL_COMMANDS;
        boolean nextOpen = option == OPEN || option != CLOSED && open[channel];
        int nextSetting = option >= OPEN ? settings[channel] : option;
        var feedback = links.moduleCommand(player, reactor, ROLES.get(channel), nextOpen ? nextSetting : 0);
        if (feedback == NuclearCommandFeedback.ACCEPTED) {
            open[channel] = nextOpen;
            settings[channel] = nextSetting;
            changed(player.level());
        }
        return feedback;
    }

    int physicalCommand(int selector) {
        if (selector < 2) return selector * CHANNEL_COMMANDS + (open[selector] ? CLOSED : OPEN);
        int channel = (selector - 2) / 2;
        int step = selector % 2 == 0 ? -5 : 5;
        return stepCommand(channel, step);
    }

    int stepCommand(int channel, int step) {
        return channel * CHANNEL_COMMANDS + Math.clamp(settings[channel] + step, 0, 100);
    }

    Readings readings() { return readings; }

    Readings sample(ServerLevel world, NuclearReactorController reactor) {
        return new Readings(identity != null, remote,
            links.valveReading(world, reactor, ROLES.get(0), settings[0], open[0]),
            links.valveReading(world, reactor, ROLES.get(1), settings[1], open[1]));
    }

    private void changed(ServerLevel world) {
        setChanged();
        update(world);
    }

    void serverTick(ServerLevel world) {
        if (identity != null && (world.getGameTime() + worldPosition.asLong()) % 10 == 0) update(world);
    }

    private void update(ServerLevel world) {
        var next = sample(world, null);
        if (!next.equals(readings)) {
            readings = next;
            world.getChunkSource().blockChanged(worldPosition);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (identity != null) output.store("identity", UUIDUtil.CODEC, identity);
        if (owner != null) output.store("owner", UUIDUtil.CODEC, owner);
        output.putBoolean("remote", remote);
        output.putIntArray("settings", new int[] { settings[0], settings[1], open[0] ? 1 : 0, open[1] ? 1 : 0 });
        output.store("equipment", CompoundTag.CODEC, links.save());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        identity = input.read("identity", UUIDUtil.CODEC).orElse(null);
        owner = input.read("owner", UUIDUtil.CODEC).orElse(null);
        remote = input.getBooleanOr("remote", false);
        int[] state = input.getIntArray("settings").orElse(null);
        for (int i = 0; i < 2; i++) {
            settings[i] = state == null || state.length != 4 ? 100 : Math.clamp(state[i], 0, 100);
            open[i] = state != null && state.length == 4 && state[i + 2] != 0;
        }
        links.load(input.read("equipment", CompoundTag.CODEC).orElseGet(CompoundTag::new), worldPosition);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return readings.write(); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void onDataPacket(Connection connection, ValueInput input) { handleUpdateTag(input); }
    @Override public void handleUpdateTag(ValueInput input) {
        readings = new Readings(input.getBooleanOr("available", false), input.getBooleanOr("remote", false),
            Valve.read(input.getIntArray("inlet").orElse(new int[0])), Valve.read(input.getIntArray("outlet").orElse(new int[0])));
    }
}
