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
    boolean installer() { return (permissions.get() & 2) != 0; }
    int result() { return Integer.compare(result.get(), 0); }

    private void updatePermissions() {
        if (owner == null || !(viewer instanceof ServerPlayer player)) return;
        permissions.set((owner.operator(player, access) == null ? 0 : 1) | (owner.canManage(player, access) ? 2 : 0));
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
        if (!(player.containerMenu instanceof NuclearBoardMenu menu) || menu.owner == null
            || menu.containerId != request.window() || !menu.session.equals(request.session()) || !menu.stillValid(player)) return false;
        var command = NuclearOperatorCommand.read(request.command());
        boolean accepted = command != null && command.valid(request.value()) && menu.apply(player, command, request.value());
        int sequence = Math.abs(menu.result.get()) % 16000 + 1;
        menu.result.set(accepted ? sequence : -sequence);
        return accepted;
    }

    private boolean apply(ServerPlayer player, NuclearOperatorCommand command, int value) {
        if (!device.board() && !(device == NuclearBoardContent.Device.EMERGENCY && command == NuclearOperatorCommand.AZ5)) return false;
        if (command == NuclearOperatorCommand.LAMP_TEST && owner.canManage(player, access)) {
            owner.press(player, access, Control.LAMP_TEST);
            return true;
        }
        var reactor = owner.operator(player, access);
        if (reactor == null || !NuclearReactorControls.tryOperatorAction(player, command) || !reactor.apply(command, value, true)) return false;
        player.level().playSound(null, access, ElnSounds.event("eln:nuclear_control_click"), SoundSource.BLOCKS, .4f, 1);
        owner.serverTick();
        return true;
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
