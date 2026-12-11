package mods.eln.nuclear;

import mods.eln.Eln;
import mods.eln.nuclear.layout.BoardLayout.Control;
import mods.eln.sound.ElnSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;
import java.util.UUID;

public final class NuclearBoardMenu extends AbstractContainerMenu {
    private final Player viewer;
    private final BlockPos root;
    private final BlockPos access;
    private final NuclearBoardContent.Device device;
    private final UUID session;
    private final NuclearBoardEntity owner;
    private final NuclearReactorBinding binding;
    private final DataSlot permissions = DataSlot.standalone();
    private final DataSlot result = DataSlot.standalone();
    private final DataSlot feedback = DataSlot.standalone();

    NuclearBoardMenu(int id, Inventory inventory, RegistryFriendlyByteBuf extra) {
        this(id, inventory, extra.readBlockPos(), extra.readBlockPos(), extra.readEnum(NuclearBoardContent.Device.class),
            extra.readUUID(), null);
    }

    NuclearBoardMenu(int id, Inventory inventory, BlockPos root, BlockPos access, NuclearBoardContent.Device device,
                             UUID session, NuclearBoardEntity owner) {
        super(NuclearBoardContent.MENU.get(), id);
        this.root = root;
        this.access = access;
        this.device = device;
        this.session = session;
        this.owner = owner;
        this.binding = owner == null ? null : owner.target();
        this.viewer = inventory.player;
        addDataSlot(permissions);
        addDataSlot(result);
        addDataSlot(feedback);
        updatePermissions();
    }

    static void open(ServerPlayer player, NuclearBoardEntity owner, BlockPos access) {
        if (!owner.access(player, access)) return;
        var session = UUID.randomUUID();
        var pos = owner.getBlockPos();
        var device = owner.device();
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) ->
            new NuclearBoardMenu(id, inventory, pos, access, device, session, owner),
            Component.translatable("block.eln." + device.id)), buf -> {
                buf.writeBlockPos(pos);
                buf.writeBlockPos(access);
                buf.writeEnum(device);
                buf.writeUUID(session);
            });
    }

    NuclearBoardEntity panel() {
        return viewer.level().getBlockEntity(root) instanceof NuclearBoardEntity panel
            && panel.device() == device ? panel : null;
    }

    NuclearBoardContent.Device device() { return device; }
    UUID session() { return session; }
    boolean operator() { return (permissions.get() & 1) != 0; }
    boolean fluidOperator() { return (permissions.get() & 4) != 0; }
    boolean installer() { return (permissions.get() & 2) != 0; }
    int result() { return Integer.compare(result.get(), 0); }
    Component feedback() {
        var values = NuclearCommandFeedback.values();
        return values[Math.clamp(feedback.get(), 0, values.length - 1)].text();
    }

    private void updatePermissions() {
        if (owner == null || !(viewer instanceof ServerPlayer player)) return;
        boolean operator = owner.operator(player, access) != null;
        var module = owner.fluidModule(player.level());
        permissions.set((operator ? 1 : 0) | (owner.canManage(player, access) ? 2 : 0)
            | (operator && module != null && module.authorized(player) ? 4 : 0));
    }

    @Override
    public void broadcastChanges() {
        updatePermissions();
        super.broadcastChanges();
    }

    @Override
    public boolean stillValid(Player player) {
        return owner == null || player instanceof ServerPlayer server && player == viewer
            && owner.access(server, access) && Objects.equals(binding, owner.target());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    static boolean handle(ServerPlayer player, Request request) {
        if (player.containerMenu instanceof NuclearFluidMenu fluid) return fluid.handle(player, request);
        if (!(player.containerMenu instanceof NuclearBoardMenu menu) || menu.owner == null
            || menu.containerId != request.window() || !menu.session.equals(request.session()) || !menu.stillValid(player)) return false;
        var command = NuclearOperatorCommand.read(request.command());
        var status = command == null || !command.valid(request.value()) ? NuclearCommandFeedback.INVALID
            : apply(player, menu.owner, menu.access, command, request.value());
        boolean accepted = status == NuclearCommandFeedback.ACCEPTED;
        if (accepted && command != NuclearOperatorCommand.WING_CONTROL && command != NuclearOperatorCommand.LAMP_TEST)
            player.level().playSound(null, menu.access, ElnSounds.event("eln:nuclear_control_click"), SoundSource.BLOCKS, .4f, 1);
        int sequence = Math.abs(menu.result.get()) % 16000 + 1;
        menu.result.set(accepted ? sequence : -sequence);
        menu.feedback.set(status.ordinal());
        return accepted;
    }

    static NuclearCommandFeedback apply(ServerPlayer player, NuclearBoardEntity owner, BlockPos access,
                                        NuclearOperatorCommand command, int value) {
        var device = owner.device();
        if (!device.board() && !(device == NuclearBoardContent.Device.EMERGENCY && command == NuclearOperatorCommand.AZ5))
            return NuclearCommandFeedback.UNSUPPORTED;
        if (command == NuclearOperatorCommand.WING_CONTROL)
            return owner.pressWing(player, access, Control.values()[value]);
        if (command == NuclearOperatorCommand.LAMP_TEST && owner.canManage(player, access)) {
            owner.press(player, access, Control.LAMP_TEST);
            return NuclearCommandFeedback.ACCEPTED;
        }
        var reactor = owner.operator(player, access);
        if (reactor == null) return owner.link() == NuclearPanelEntity.Link.LINKED
            ? NuclearCommandFeedback.UNAUTHORIZED : NuclearCommandFeedback.UNAVAILABLE;
        if (command == NuclearOperatorCommand.FLUID_ACTION && value < NuclearFluidModule.LINK_MODULE) {
            var module = owner.fluidModule(player.level());
            if (module == null) return NuclearCommandFeedback.UNAVAILABLE;
            var result = module.command(player, reactor, value);
            if (result == NuclearCommandFeedback.ACCEPTED) owner.refreshFluidModule(player.level(), reactor);
            return result;
        }
        if (!NuclearReactorControls.tryOperatorAction(player, command)) return NuclearCommandFeedback.RATE_LIMIT;
        switch (command) {
            case FLUID_ACTION -> {
                if (!owner.canManage(player, access)) return NuclearCommandFeedback.UNAUTHORIZED;
                if (value == NuclearFluidModule.LINK_MODULE) NuclearEquipmentLinks.armModule(player, owner);
                else owner.bindFluidModule(null);
                return NuclearCommandFeedback.ACCEPTED;
            }
            case SANDBOX_INTENSITY -> {
                if (!reactor.setSandboxIntensity(player, value)) return NuclearCommandFeedback.SANDBOX_LOCKED;
                owner.serverTick();
                return NuclearCommandFeedback.ACCEPTED;
            }
            case LOAD_ASSEMBLY, TAKE_SPENT -> {
                return reactor.transferAssembly(player, command == NuclearOperatorCommand.LOAD_ASSEMBLY);
            }
            case EQUIPMENT_LINK, EQUIPMENT_UNLINK -> {
                if (!owner.canManage(player, access)) return NuclearCommandFeedback.UNAUTHORIZED;
                var role = NuclearEquipmentLinks.Role.values()[value];
                if (command == NuclearOperatorCommand.EQUIPMENT_LINK) NuclearEquipmentLinks.arm(player, owner, role);
                else {
                    owner.equipment().unlink(role);
                    owner.equipmentChanged();
                }
                return NuclearCommandFeedback.ACCEPTED;
            }
            case EQUIPMENT_SET, EQUIPMENT_AUTO -> {
                boolean auto = command == NuclearOperatorCommand.EQUIPMENT_AUTO;
                int role = auto ? value : value / 101;
                var response = owner.equipment().command(player, reactor, NuclearEquipmentLinks.Role.values()[role],
                    auto ? 100 : value % 101, auto);
                if (response == NuclearCommandFeedback.ACCEPTED) owner.equipmentChanged();
                return response;
            }
            default -> { }
        }
        if (!reactor.apply(command, value, true)) return reactor.rejection(command);
        owner.serverTick();
        return NuclearCommandFeedback.ACCEPTED;
    }

    public record Request(int window, UUID session, int command, int value) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Eln.MODID, "nuclear_operator_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.of((buf, request) -> {
            buf.writeVarInt(request.window());
            buf.writeUUID(request.session());
            buf.writeByte(request.command());
            buf.writeVarInt(request.value());
        }, buf -> new Request(buf.readVarInt(), buf.readUUID(), buf.readUnsignedByte(), buf.readVarInt()));

        @Override
        public Type<Request> type() { return TYPE; }
    }
}
