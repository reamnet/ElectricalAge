package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

public final class NuclearFluidMenu extends AbstractContainerMenu {
    private final Player viewer;
    private final BlockPos position;
    private final NuclearFluidModule module;
    private final UUID session;
    private final DataSlot authorized = DataSlot.standalone();
    private final DataSlot feedback = DataSlot.standalone();

    NuclearFluidMenu(int id, Inventory inventory, RegistryFriendlyByteBuf extra) {
        this(id, inventory, extra.readBlockPos(), extra.readUUID(), null);
    }

    private NuclearFluidMenu(int id, Inventory inventory, BlockPos position, UUID session, NuclearFluidModule module) {
        super(NuclearFluidModuleBlock.MENU.get(), id);
        this.viewer = inventory.player;
        this.position = position;
        this.session = session;
        this.module = module;
        addDataSlot(authorized);
        addDataSlot(feedback);
        updatePermissions();
    }

    static void open(ServerPlayer player, NuclearFluidModule module) {
        if (!module.accessible(player)) return;
        BlockPos at = module.getBlockPos();
        UUID session = UUID.randomUUID();
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new NuclearFluidMenu(id, inventory, at, session, module),
            Component.translatable(NuclearFluidModuleBlock.TITLE)), buf -> {
                buf.writeBlockPos(at);
                buf.writeUUID(session);
            });
    }

    UUID session() { return session; }
    boolean authorized() { return authorized.get() != 0; }
    NuclearCommandFeedback feedback() {
        return feedback.get() == 0 ? null : NuclearCommandFeedback.values()[feedback.get() - 1];
    }

    NuclearFluidModule.Readings readings() {
        return viewer.level().getBlockEntity(position) instanceof NuclearFluidModule found
            ? found.readings() : NuclearFluidModule.Readings.OFFLINE;
    }

    private void updatePermissions() {
        if (module != null && viewer instanceof ServerPlayer player) authorized.set(module.authorized(player) ? 1 : 0);
    }

    @Override public void broadcastChanges() {
        updatePermissions();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return player == viewer && (module == null || player instanceof ServerPlayer server && module.accessible(server));
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    boolean handle(ServerPlayer player, NuclearBoardMenu.Request request) {
        if (module == null || containerId != request.window() || !session.equals(request.session()) || !stillValid(player)) return false;
        var command = NuclearOperatorCommand.read(request.command());
        var result = command == NuclearOperatorCommand.FLUID_ACTION && command.valid(request.value())
            ? module.command(player, null, request.value()) : NuclearCommandFeedback.INVALID;
        feedback.set(result.ordinal() + 1);
        return result == NuclearCommandFeedback.ACCEPTED;
    }
}
