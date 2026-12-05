package mods.eln.nuclear;

import mods.eln.fluid.FluidWorld;
import mods.eln.mechanical.ShaftSteamTurbineElement;
import mods.eln.node.NodeBase;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.node.voxel.ValvePart;
import mods.eln.node.voxel.VoxelNode;
import mods.eln.oil.SteamGeneratorElement;
import mods.eln.oil.SteamValveControl;
import mods.eln.oil.SubmersiblePumpElement;
import mods.eln.sim.fluid.FluidDevice;
import mods.eln.sim.fluid.FluidNode;
import mods.eln.transparentnode.industrial.ScadaLink;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Field links reuse the SCADA Linker and the destination's live fluid and control interfaces. */
public final class NuclearEquipmentLinks {
    enum Role {
        INLET, PUMP, OUTLET, TURBINE;
        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    enum Status { UNLINKED, UNAVAILABLE, DISCONNECTED, EXTERNAL, READY }
    record Reading(Status status, int requested, int actual, int watts, boolean automatic, boolean switchOnly) {
        static final Reading UNLINKED = new Reading(Status.UNLINKED, 0, 0, 0, false, false);
    }
    private record Link(BlockPos position, UUID identity, int part, UUID automaticOperator) {
        boolean automatic() { return automaticOperator != null; }
    }
    private record Pairing(NuclearBoardEntity board, NuclearReactorBinding reactor, Role role, long until) { }
    private record Target(NodeBase node, Object device) {
        int part() { return device instanceof ValvePart valve ? valve.id : -1; }

        List<FluidNode> ports() {
            if (device instanceof ValvePart valve) return ((VoxelNode) node).valveTerminals(valve);
            var devicePorts = ((FluidDevice) device).fluidPorts();
            if (devicePorts.isEmpty()) return List.of();
            return List.of(devicePorts.getFirst().node());
        }

        SteamValveControl steamControl() {
            return switch (device) {
                case SteamGeneratorElement turbine -> turbine.controls;
                case ShaftSteamTurbineElement turbine -> turbine.controls;
                default -> throw new IllegalStateException("No turbine control");
            };
        }

        double requested() {
            return switch (device) {
                case ValvePart valve -> valve.mode == ValvePart.CONTROL && Double.isFinite(valve.localSetting)
                    ? valve.localSetting : valve.opening();
                case SubmersiblePumpElement pump -> pump.localSpeed();
                default -> steamControl().throttle;
            };
        }

        double actual() {
            return switch (device) {
                case ValvePart valve -> valve.opening();
                case SubmersiblePumpElement pump -> pump.driveSpeed();
                case SteamGeneratorElement turbine -> turbine.gate;
                case ShaftSteamTurbineElement turbine -> turbine.tripped ? 0 : Math.min(turbine.gate, turbine.controls.limit);
                default -> 0;
            };
        }

        int watts() {
            double watts = switch (device) {
                case SubmersiblePumpElement pump -> pump.motor.getP();
                case SteamGeneratorElement turbine -> turbine.source.getEffectiveP();
                case ShaftSteamTurbineElement turbine -> turbine.shaftW;
                default -> 0;
            };
            return (int) Math.round(Math.clamp(watts, 0, Integer.MAX_VALUE));
        }

        boolean available() {
            return node.isAdded() && (!(node instanceof TransparentNode transparent) || !transparent.element.isBurnt());
        }

        boolean external() {
            return switch (device) {
                case ValvePart valve -> valve.signalled();
                case SubmersiblePumpElement pump -> pump.wiredSpeed();
                default -> steamControl().controlExternal || steamControl().hasRegulator();
            };
        }

        boolean set(double value, boolean auto) {
            return switch (device) {
                case ValvePart valve -> ((VoxelNode) node).setValveOpening(valve, value);
                case SubmersiblePumpElement pump -> pump.setLocalSpeed(value);
                default -> {
                    var controls = steamControl();
                    if (auto) controls.manual = false;
                    yield controls.setLocalThrottle(value);
                }
            };
        }
    }

    private static final Map<ServerPlayer, Pairing> PAIRINGS = new WeakHashMap<>();
    private final EnumMap<Role, Link> links = new EnumMap<>(Role.class);

    static void arm(ServerPlayer player, NuclearBoardEntity board, Role role) {
        PAIRINGS.put(player, new Pairing(board, board.target(), role, player.level().getGameTime() + 600));
        player.closeContainer();
        player.sendOverlayMessage(Component.translatable("eln.nuclear.board.equipment.pair",
            Component.translatable("eln.nuclear.board.equipment." + role.key())));
    }

    public static boolean pair(ServerPlayer player, BlockPos position) {
        var pairing = PAIRINGS.remove(player);
        if (pairing == null || player.level().getGameTime() > pairing.until()) return false;
        var world = player.level();
        var board = pairing.board();
        var role = pairing.role();
        if (!board.isAvailable(world) || !pairing.reactor().equals(board.target()) || board.operatorAtDistance(player) == null
            || !canControlAt(player, position) || position.distSqr(board.getBlockPos()) > 64 * 64) {
            player.sendOverlayMessage(NuclearCommandFeedback.UNAUTHORIZED.text());
            return true;
        }
        var target = pick(world, position, role);
        if (target == null || !target.available()) {
            player.sendOverlayMessage(NuclearCommandFeedback.UNSUPPORTED.text());
            return true;
        }
        board.equipment().links.put(role, new Link(position.immutable(), target.node().bindFieldLink(), target.part(), null));
        board.equipmentChanged();
        player.sendOverlayMessage(Component.translatable("eln.nuclear.board.equipment.paired"));
        return true;
    }

    private static boolean canControlAt(ServerPlayer player, BlockPos at) {
        return player.mayBuild() && !player.isSpectator() && player.level().mayInteract(player, at);
    }

    private static Target pick(ServerLevel world, BlockPos at, Role role) {
        var node = ScadaLink.INSTANCE.loadedNode(world, at);
        return switch (role) {
            case INLET, OUTLET -> node instanceof VoxelNode voxel ? voxel.parts.stream()
                .filter(part -> part instanceof ValvePart valve && valve.mode != ValvePart.PRESSURE && valve.id >= 0)
                .findFirst().map(part -> new Target(voxel, part)).orElse(null) : null;
            case PUMP -> node instanceof TransparentNode pump && pump.element instanceof SubmersiblePumpElement
                ? new Target(pump, pump.element) : null;
            case TURBINE -> node instanceof TransparentNode turbine && (turbine.element instanceof SteamGeneratorElement
                || turbine.element instanceof ShaftSteamTurbineElement) ? new Target(turbine, turbine.element) : null;
        };
    }

    private Target resolve(ServerLevel world, Role role) {
        var link = links.get(role);
        if (link == null) return null;
        var target = pick(world, link.position(), role);
        return target != null && target.part() == link.part() && link.identity().equals(target.node().fieldLinkIdentity())
            && target.available() ? target : null;
    }

    private static boolean connected(NuclearReactorController reactor, Role role, Target target) {
        var circuit = FluidWorld.networkOf(reactor.equipmentPort(role == Role.INLET || role == Role.PUMP));
        return circuit != null && target.ports().stream().anyMatch(port -> FluidWorld.networkOf(port) == circuit);
    }

    NuclearCommandFeedback command(ServerPlayer player, NuclearReactorController reactor, Role role, int value, boolean auto) {
        var link = links.get(role);
        var target = resolve(player.level(), role);
        if (link == null || target == null) return NuclearCommandFeedback.UNAVAILABLE;
        if (!canControlAt(player, link.position())) return NuclearCommandFeedback.UNAUTHORIZED;
        if (!connected(reactor, role, target)) return NuclearCommandFeedback.DISCONNECTED;
        if (target.external()) return NuclearCommandFeedback.EXTERNAL;
        if (!target.set(value / 100.0, auto)) return NuclearCommandFeedback.UNSUPPORTED;
        links.put(role, new Link(link.position(), link.identity(), link.part(), auto ? player.getUUID() : null));
        return NuclearCommandFeedback.ACCEPTED;
    }

    void unlink(Role role) { links.remove(role); }
    void clear() { links.clear(); }

    void tickAutomatic(ServerLevel world, NuclearReactorController reactor) {
        if (reactor == null || !reactor.status().available()) return;
        var status = reactor.status();
        for (var entry : links.entrySet()) {
            var link = entry.getValue();
            if (!link.automatic()) continue;
            var player = world.getServer().getPlayerList().getPlayer(link.automaticOperator());
            if (player == null || !reactor.authorized(player) || !canControlAt(player, link.position())) continue;
            var role = entry.getKey();
            var target = resolve(world, role);
            if (target == null || target.external() || !connected(reactor, role, target)) continue;
            if (role == Role.PUMP || role == Role.INLET) {
                // Idle fills use a reserve band. Generation and cooldown keep the entire native feed available.
                if (status.state() == NuclearReactorState.RUNNING || status.state() == NuclearReactorState.COOLDOWN
                    || status.water() < .75) {
                    if (target.requested() != 1) target.set(1, true);
                } else if (status.water() >= .95 && target.requested() != 0) target.set(0, true);
            } else if (target.requested() != 1) {
                target.set(1, true);
            }
        }
    }

    List<Reading> sample(ServerLevel world, NuclearReactorController reactor) {
        return Arrays.stream(Role.values()).map(role -> {
            var link = links.get(role);
            if (link == null) return Reading.UNLINKED;
            var target = resolve(world, role);
            if (target == null || reactor == null) return new Reading(Status.UNAVAILABLE, 0, 0, 0, link.automatic(), false);
            var status = !connected(reactor, role, target) ? Status.DISCONNECTED : target.external() ? Status.EXTERNAL : Status.READY;
            boolean toggle = target.device() instanceof ValvePart valve && valve.mode == ValvePart.ON_OFF;
            return new Reading(status, percent(target.requested()), percent(target.actual()), target.watts(), link.automatic(), toggle);
        }).toList();
    }

    private static int percent(double fraction) { return (int) Math.round(Math.clamp(fraction, 0, 1) * 100); }

    CompoundTag save() {
        var saved = new CompoundTag();
        links.forEach((role, link) -> {
            var entry = new CompoundTag();
            entry.store("pos", BlockPos.CODEC, link.position());
            entry.store("id", UUIDUtil.CODEC, link.identity());
            entry.putInt("part", link.part());
            if (link.automatic()) entry.store("automatic_operator", UUIDUtil.CODEC, link.automaticOperator());
            saved.put(role.key(), entry);
        });
        return saved;
    }

    void load(CompoundTag saved, BlockPos board) {
        links.clear();
        for (var role : Role.values()) saved.getCompound(role.key()).ifPresent(entry -> {
            var position = entry.read("pos", BlockPos.CODEC).orElse(null);
            var id = entry.read("id", UUIDUtil.CODEC).orElse(null);
            int part = entry.getIntOr("part", -1);
            if (position != null && position.distSqr(board) <= 64 * 64 && id != null && part >= -1)
                links.put(role, new Link(position, id, part, entry.read("automatic_operator", UUIDUtil.CODEC).orElse(null)));
        });
    }

    static CompoundTag writeReadings(List<Reading> readings) {
        var tag = new CompoundTag();
        for (int i = 0; i < readings.size(); i++) {
            var reading = readings.get(i);
            tag.putIntArray(Role.values()[i].key(), new int[] { reading.status().ordinal(), reading.requested(),
                reading.actual(), reading.watts(), reading.automatic() ? 1 : 0, reading.switchOnly() ? 1 : 0 });
        }
        return tag;
    }

    static List<Reading> readReadings(CompoundTag tag) {
        return Arrays.stream(Role.values()).map(role -> {
            int[] row = tag.getIntArray(role.key()).orElse(null);
            return row == null || row.length != 6 || row[0] < 0 || row[0] >= Status.values().length ? Reading.UNLINKED
                : new Reading(Status.values()[row[0]], row[1], row[2], row[3], row[4] != 0, row[5] != 0);
        }).toList();
    }
}
