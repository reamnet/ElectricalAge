package mods.eln.nuclear;

import mods.eln.Eln;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Shared range, identity and authorization checks for the local menu and external controls. */
public final class NuclearReactorControls {
    public static final int MAX_LINK_DISTANCE = 64;
    public static final int ACTION_INTERVAL = 4;
    public static final int MENU_DISTANCE = 8;
    private static final Map<ServerPlayer, Integer> LAST_ACTION = new WeakHashMap<>();

    public enum Action {
        START(0), STOP(1);

        private final int wireId;
        Action(int wireId) { this.wireId = wireId; }
        public int wireId() { return wireId; }
    }

    /** Registered server access points recheck their own live identity before every action. */
    @FunctionalInterface
    public interface AccessPoint {
        boolean matches(ServerLevel world, BlockPos position, NuclearReactorBinding binding);
    }

    public static final AccessPoint LOCAL = (world, pos, binding) -> binding.position().equals(pos);

    private NuclearReactorControls() {}

    public static NuclearReactorStatus read(ServerLevel world, BlockPos access, NuclearReactorBinding binding) {
        var controller = linked(world, access, binding);
        return controller == null ? NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF) : controller.status();
    }

    static NuclearReactorController linked(ServerLevel world, BlockPos access, NuclearReactorBinding binding) {
        return binding != null && access.distSqr(binding.position()) <= MAX_LINK_DISTANCE * MAX_LINK_DISTANCE
            && NuclearReactorController.isLoaded(world, access) ? NuclearReactorController.resolve(world, binding) : null;
    }

    public static boolean handle(ServerPlayer player, Request request) {
        if (!(player.containerMenu instanceof NuclearReactorMenu menu) || menu.containerId != request.containerId()
            || !menu.session().equals(request.session())) return false;
        Action action = switch (request.action()) {
            case 0 -> Action.START;
            case 1 -> Action.STOP;
            default -> null;
        };
        if (action == null) return false;
        var controller = menu.controller(player);
        return controller != null && apply(player, controller, action);
    }

    /** A physical button arrives through vanilla's validated block interaction. */
    static boolean press(ServerPlayer player, NuclearPanelEntity panel, Action action) {
        var world = player.level();
        var pos = panel.getBlockPos();
        if (!NuclearReactorMenu.nearAccess(player, pos) || !panel.isPresent(world, pos)) return false;
        var controller = linked(world, pos, panel.target());
        return controller != null && controller.authorized(player) && apply(player, controller, action);
    }

    private static boolean apply(ServerPlayer player, NuclearReactorController controller, Action action) {
        return tryOperatorAction(player, action == Action.START ? NuclearOperatorCommand.START : NuclearOperatorCommand.STOP)
            && controller.apply(action);
    }

    static boolean tryOperatorAction(ServerPlayer player, NuclearOperatorCommand command) {
        if (command == NuclearOperatorCommand.AZ5) return true;
        int tick = player.level().getServer().getTickCount();
        Integer last = LAST_ACTION.get(player);
        if (last != null && tick - last < ACTION_INTERVAL) return false;
        LAST_ACTION.put(player, tick);
        return true;
    }

    public record Request(int containerId, UUID session, int action) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Eln.MODID, "nuclear_reactor_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of(
            (buf, value) -> {
                buf.writeVarInt(value.containerId());
                buf.writeUUID(value.session());
                buf.writeByte(value.action());
            },
            buf -> new Request(buf.readVarInt(), buf.readUUID(), buf.readUnsignedByte()));

        @Override
        public Type<Request> type() { return TYPE; }
    }
}
