package mods.eln.nuclear;

import mods.eln.fluid.FluidWorld;
import mods.eln.mechanical.ShaftSteamTurbineElement;
import mods.eln.node.NodeBase;
import mods.eln.node.transparent.TransparentNode;
import mods.eln.node.transparent.TransparentNodeElement;
import mods.eln.node.voxel.ValvePart;
import mods.eln.node.voxel.VoxelNode;
import mods.eln.oil.SteamGeneratorElement;
import mods.eln.oil.SteamValveControl;
import mods.eln.oil.SubmersiblePumpElement;
import mods.eln.sim.fluid.FluidDevice;
import mods.eln.sim.fluid.FluidNode;
import mods.eln.transparentnode.industrial.ScadaLink;
import mods.eln.transparentnode.industrial.LoadBankElement;
import mods.eln.transparentnode.battery.BatteryTerminal;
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
        INLET, PUMP, OUTLET, TURBINE, LOAD;
        String key() { return name().toLowerCase(Locale.ROOT); }
    }

    enum Status { UNLINKED, UNAVAILABLE, DISCONNECTED, EXTERNAL, READY }
    record Reading(Status status, int requested, int actual, int watts, boolean automatic, boolean switchOnly) {
        static final Reading UNLINKED = new Reading(Status.UNLINKED, 0, 0, 0, false, false);
    }
    private record Link(BlockPos position, UUID identity, int part, UUID automaticOperator, double loadCeiling) {
        boolean automatic() { return automaticOperator != null; }
    }
    private record Pairing(net.minecraft.world.level.block.entity.BlockEntity source, NuclearReactorBinding reactor, Role role, long until) { }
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

        double requested(double ceiling) {
            return switch (device) {
                case ValvePart valve -> valve.mode == ValvePart.CONTROL && Double.isFinite(valve.localSetting)
                    ? valve.localSetting : valve.opening();
                case SubmersiblePumpElement pump -> pump.localSpeed();
                case LoadBankElement bank -> bank.getUnit().getEnabled() ? bank.getUnit().getDemand() / ceiling : 0;
                default -> steamControl().throttle;
            };
        }

        double actual(double ceiling) {
            return switch (device) {
                case ValvePart valve -> valve.opening();
                case SubmersiblePumpElement pump -> pump.driveSpeed();
                case SteamGeneratorElement turbine -> turbine.admission();
                case ShaftSteamTurbineElement turbine -> turbine.tripped ? 0 : Math.min(turbine.gate, turbine.controls.limit);
                case LoadBankElement bank -> bank.getUnit().getWatts() / ceiling;
                default -> 0;
            };
        }

        int watts() {
            double watts = switch (device) {
                case SubmersiblePumpElement pump -> pump.motor.getP();
                case SteamGeneratorElement turbine -> turbine.source.getEffectiveP();
                case ShaftSteamTurbineElement turbine -> turbine.shaftW;
                case LoadBankElement bank -> bank.getUnit().getWatts();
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
                case LoadBankElement bank -> bank.wiredInhibit();
                default -> steamControl().controlExternal || steamControl().hasRegulator();
            };
        }

        boolean set(double value, boolean auto, double ceiling) {
            return switch (device) {
                case ValvePart valve -> ((VoxelNode) node).setValveOpening(valve, value);
                case SubmersiblePumpElement pump -> pump.setLocalSpeed(value);
                case LoadBankElement bank -> {
                    var unit = bank.getUnit();
                    if (!unit.applySettings(new double[] { unit.getNominal(), ceiling * value })) yield false;
                    unit.setEnabled(value > 0);
                    bank.needPublish();
                    yield true;
                }
                default -> {
                    var controls = steamControl();
                    if (auto) controls.manual = false;
                    yield controls.setLocalThrottle(value);
                }
            };
        }
    }

    static void arm(ServerPlayer player, NuclearFluidModule module, Role role) {
        PAIRINGS.put(player, new Pairing(module, null, role, player.level().getGameTime() + 600));
        player.closeContainer();
        player.sendOverlayMessage(Component.literal("Use the SCADA Linker on the " + role.key() + " throttle or control valve."));
    }

    static void armModule(ServerPlayer player, NuclearBoardEntity board) {
        PAIRINGS.put(player, new Pairing(board, board.target(), null, player.level().getGameTime() + 600));
        player.closeContainer();
        player.sendOverlayMessage(Component.literal("Use the SCADA Linker on the Reactor Fluid Control Module."));
    }

    private static final Map<ServerPlayer, Pairing> PAIRINGS = new WeakHashMap<>();
    private final EnumMap<Role, Link> links = new EnumMap<>(Role.class);

    static void arm(ServerPlayer player, NuclearBoardEntity board, Role role) {
        PAIRINGS.put(player, new Pairing(board, board.target(), role, player.level().getGameTime() + 600));
        player.closeContainer();
        player.sendOverlayMessage(Component.translatable("eln.nuclear.board.equipment.pair",
            Component.translatable("eln.nuclear.board.equipment." + role.key())));
    }

    public static boolean pair(ServerPlayer player, BlockPos clicked, Object picked) {
        var pairing = PAIRINGS.remove(player);
        if (pairing == null || player.level().getGameTime() > pairing.until()) return false;
        var world = player.level();
        var role = pairing.role();
        if (pairing.source() instanceof NuclearFluidModule module) {
            player.sendOverlayMessage(module.pairValve(player, role, clicked, picked).text());
            return true;
        }
        var board = (NuclearBoardEntity) pairing.source();
        var position = picked instanceof TransparentNodeElement transparent
            ? transparent.coordonate().pos() : clicked;
        if (!board.isAvailable(world) || !pairing.reactor().equals(board.target()) || board.operatorAtDistance(player) == null
            || !canControlAt(player, clicked) || !canControlAt(player, position)
            || position.distSqr(board.getBlockPos()) > 64 * 64) {
            player.sendOverlayMessage(NuclearCommandFeedback.UNAUTHORIZED.text());
            return true;
        }
        if (role == null) {
            var module = NuclearFluidModule.capture(player, clicked);
            if (module == null) player.sendOverlayMessage(NuclearCommandFeedback.UNAUTHORIZED.text());
            else {
                board.bindFluidModule(module);
                player.sendOverlayMessage(NuclearCommandFeedback.ACCEPTED.text());
            }
            return true;
        }
        var target = picked instanceof mods.eln.item.EquipmentPick.LocatedValve valve && valveRole(role)
            ? new Target(valve.getNode(), valve.getValve()) : pick(world, position, role);
        if (target == null || !target.available()
            || target.device() instanceof ValvePart valve && (valve.id < 0 || valve.mode == ValvePart.PRESSURE)) {
            player.sendOverlayMessage(NuclearCommandFeedback.UNSUPPORTED.text());
            return true;
        }
        double ceiling = target.device() instanceof LoadBankElement bank ? bank.getUnit().getDemand() : 0;
        if (role == Role.LOAD && ceiling <= 0) {
            player.sendOverlayMessage(Component.translatable("eln.nuclear.board.equipment.load_ceiling"));
            return true;
        }
        board.equipment().links.put(role, new Link(position.immutable(), target.node().bindFieldLink(), target.part(), null, ceiling));
        board.equipmentChanged();
        player.sendOverlayMessage(Component.translatable("eln.nuclear.board.equipment.paired"));
        return true;
    }

    static boolean canControlAt(ServerPlayer player, BlockPos at) {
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
            case LOAD -> node instanceof TransparentNode bank && bank.element instanceof LoadBankElement
                ? new Target(bank, bank.element) : null;
        };
    }

    private Target resolve(ServerLevel world, Role role) {
        var link = links.get(role);
        if (link == null) return null;
        Target target;
        if (valveRole(role) && ScadaLink.INSTANCE.loadedNode(world, link.position()) instanceof VoxelNode voxel
            && voxel.partById(link.part()) instanceof ValvePart valve && valve.mode != ValvePart.PRESSURE) {
            target = new Target(voxel, valve);
        } else target = pick(world, link.position(), role);
        return target != null && target.part() == link.part() && link.identity().equals(target.node().fieldLinkIdentity())
            && target.available() ? target : null;
    }

    static boolean valveRole(Role role) { return role == Role.INLET || role == Role.OUTLET; }

    NuclearCommandFeedback pairModuleValve(ServerLevel world, Role role, BlockPos position, Object picked) {
        var target = picked instanceof mods.eln.item.EquipmentPick.LocatedValve valve
            ? new Target(valve.getNode(), valve.getValve()) : pick(world, position, role);
        if (target == null || !target.available() || !(target.device() instanceof ValvePart valve)
            || valve.id < 0 || valve.mode != ValvePart.THROTTLE && valve.mode != ValvePart.CONTROL)
            return NuclearCommandFeedback.UNSUPPORTED;
        var opposite = links.get(role == Role.INLET ? Role.OUTLET : Role.INLET);
        if (opposite != null && opposite.position().equals(position) && opposite.part() == target.part()
            && opposite.identity().equals(target.node().fieldLinkIdentity())) return NuclearCommandFeedback.INVALID;
        links.put(role, new Link(position.immutable(), target.node().bindFieldLink(), target.part(), null, 0));
        return NuclearCommandFeedback.ACCEPTED;
    }

    NuclearFluidModule.Valve valveReading(ServerLevel world, NuclearReactorController reactor, Role role, int setting, boolean open) {
        if (!links.containsKey(role)) return new NuclearFluidModule.Valve(Status.UNLINKED, setting, open, 0, 0);
        var target = resolve(world, role);
        if (target == null) return new NuclearFluidModule.Valve(Status.UNAVAILABLE, setting, open, 0, 0);
        var link = ((VoxelNode) target.node()).valveLink((ValvePart) target.device());
        var status = link == null || link.edge == null || reactor != null && !connected(world, reactor, role, target)
            ? Status.DISCONNECTED : target.external() ? Status.EXTERNAL : Status.READY;
        double rate = link == null || link.edge == null ? 0 : role == Role.INLET ? link.edge.fLiquid : link.edge.fVapour;
        return new NuclearFluidModule.Valve(status, setting, open, percent(target.actual(0)),
            (int) Math.round(Math.clamp(Math.abs(rate) * 1000, 0, Integer.MAX_VALUE)));
    }

    NuclearCommandFeedback moduleCommand(ServerPlayer player, NuclearReactorController reactor, Role role, int value) {
        var link = links.get(role);
        var target = resolve(player.level(), role);
        if (link == null || target == null) return NuclearCommandFeedback.UNAVAILABLE;
        if (!canControlAt(player, link.position())) return NuclearCommandFeedback.UNAUTHORIZED;
        if (target.ports().isEmpty() || reactor != null && !connected(player.level(), reactor, role, target))
            return NuclearCommandFeedback.DISCONNECTED;
        if (target.external()) return NuclearCommandFeedback.EXTERNAL;
        return target.set(value / 100.0, false, 0) ? NuclearCommandFeedback.ACCEPTED : NuclearCommandFeedback.UNSUPPORTED;
    }

    private boolean connected(ServerLevel world, NuclearReactorController reactor, Role role, Target target) {
        if (role == Role.LOAD) {
            var turbine = resolve(world, Role.TURBINE);
            return turbine != null && turbine.device() instanceof SteamGeneratorElement generator
                && connected(world, reactor, Role.TURBINE, turbine)
                && BatteryTerminal.hasConductorPath(generator.load, ((LoadBankElement) target.device()).getUnit().getInput());
        }
        var circuit = FluidWorld.networkOf(reactor.equipmentPort(role == Role.INLET || role == Role.PUMP));
        return circuit != null && target.ports().stream().anyMatch(port -> FluidWorld.networkOf(port) == circuit);
    }

    NuclearCommandFeedback command(ServerPlayer player, NuclearReactorController reactor, Role role, int value, boolean auto) {
        if (auto && reactor.manualSandbox()) return NuclearCommandFeedback.MANUAL_SANDBOX;
        var link = links.get(role);
        var target = resolve(player.level(), role);
        var permission = controlPermission(player, reactor, role, link, target);
        if (permission != NuclearCommandFeedback.ACCEPTED) return permission;
        double setting = auto && role == Role.LOAD ? reactor.instruments().output() / 100.0 : value / 100.0;
        return applySetting(player, role, setting, auto, link, target);
    }

    private NuclearCommandFeedback applySetting(ServerPlayer player, Role role, double setting, boolean auto, Link link, Target target) {
        if (!target.set(setting, auto, link.loadCeiling())) return NuclearCommandFeedback.UNSUPPORTED;
        links.put(role, new Link(link.position(), link.identity(), link.part(), auto ? player.getUUID() : null, link.loadCeiling()));
        return NuclearCommandFeedback.ACCEPTED;
    }

    NuclearCommandFeedback nudge(ServerPlayer player, NuclearReactorController reactor, Role role, int step) {
        var link = links.get(role);
        var target = resolve(player.level(), role);
        var permission = controlPermission(player, reactor, role, link, target);
        if (permission != NuclearCommandFeedback.ACCEPTED) return permission;
        if (target.device() instanceof ValvePart valve && valve.mode == ValvePart.ON_OFF) return NuclearCommandFeedback.UNSUPPORTED;
        int setting = Math.clamp(percent(target.requested(link.loadCeiling())) + step, 0, 100);
        return applySetting(player, role, setting / 100.0, false, link, target);
    }

    NuclearCommandFeedback manual(ServerPlayer player, NuclearReactorController reactor, Role role) {
        var link = links.get(role);
        var permission = controlPermission(player, reactor, role, link, resolve(player.level(), role));
        if (permission != NuclearCommandFeedback.ACCEPTED) return permission;
        links.put(role, new Link(link.position(), link.identity(), link.part(), null, link.loadCeiling()));
        return NuclearCommandFeedback.ACCEPTED;
    }

    private NuclearCommandFeedback controlPermission(ServerPlayer player, NuclearReactorController reactor, Role role,
                                                       Link link, Target target) {
        if (link == null || target == null) return NuclearCommandFeedback.UNAVAILABLE;
        if (!canControlAt(player, link.position())) return NuclearCommandFeedback.UNAUTHORIZED;
        if (!connected(player.level(), reactor, role, target)) return NuclearCommandFeedback.DISCONNECTED;
        if (target.external()) return NuclearCommandFeedback.EXTERNAL;
        return NuclearCommandFeedback.ACCEPTED;
    }

    void unlink(Role role) { links.remove(role); }
    void clear() { links.clear(); }

    void tickAutomatic(ServerLevel world, NuclearReactorController reactor) {
        if (reactor == null || !reactor.status().available() || reactor.manualSandbox()) return;
        var status = reactor.status();
        for (var entry : links.entrySet()) {
            var link = entry.getValue();
            if (!link.automatic()) continue;
            var player = world.getServer().getPlayerList().getPlayer(link.automaticOperator());
            if (player == null || !reactor.authorized(player) || !canControlAt(player, link.position())) continue;
            var role = entry.getKey();
            var target = resolve(world, role);
            if (target == null || target.external() || !connected(world, reactor, role, target)) continue;
            double requested = target.requested(link.loadCeiling());
            if (role == Role.LOAD) {
                double setting = reactor.instruments().output() / 100.0;
                if (Math.abs(requested - setting) > .005) target.set(setting, true, link.loadCeiling());
                continue;
            }
            if (role == Role.PUMP || role == Role.INLET) {
                // Idle fills use a reserve band. Generation and cooldown keep the entire native feed available.
                if (status.state() == NuclearReactorState.RUNNING || status.state() == NuclearReactorState.COOLDOWN
                    || status.water() < .75) {
                    if (requested != 1) target.set(1, true, 0);
                } else if (status.water() >= .95 && requested != 0) target.set(0, true, 0);
            } else if (requested != 1) {
                target.set(1, true, 0);
            }
        }
    }

    List<Reading> sample(ServerLevel world, NuclearReactorController reactor) {
        return Arrays.stream(Role.values()).map(role -> {
            var link = links.get(role);
            if (link == null) return Reading.UNLINKED;
            var target = resolve(world, role);
            if (target == null || reactor == null) return new Reading(Status.UNAVAILABLE, 0, 0, 0, link.automatic(), false);
            var status = !connected(world, reactor, role, target) ? Status.DISCONNECTED : target.external() ? Status.EXTERNAL : Status.READY;
            boolean toggle = target.device() instanceof ValvePart valve && valve.mode == ValvePart.ON_OFF;
            return new Reading(status, percent(target.requested(link.loadCeiling())), percent(target.actual(link.loadCeiling())),
                target.watts(), link.automatic(), toggle);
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
            if (role == Role.LOAD) entry.putDouble("load_ceiling", link.loadCeiling());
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
            double ceiling = entry.getDoubleOr("load_ceiling", 0);
            if (position != null && position.distSqr(board) <= 64 * 64 && id != null && part >= -1
                && (role != Role.LOAD || Double.isFinite(ceiling) && ceiling > 0 && ceiling <= 1e6))
                links.put(role, new Link(position, id, part, entry.read("automatic_operator", UUIDUtil.CODEC).orElse(null), ceiling));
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
