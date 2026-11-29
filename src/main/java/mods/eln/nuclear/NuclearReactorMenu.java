package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalInt;
import java.util.UUID;

/** Server menu and action session. The art handoff supplies the screen and opens this menu through world interaction. */
public final class NuclearReactorMenu extends AbstractContainerMenu {
    private static final int DEVICE_SLOTS = 2;
    private final BlockPos controllerPos;
    private final BlockPos accessPos;
    private final UUID session;
    private final NuclearReactorBinding binding;
    private final NuclearReactorControls.AccessPoint access;
    private final ServerLevel world;
    private final Inventory playerInventory;
    private final NuclearReactorController viewOwner;

    NuclearReactorMenu(int id, Inventory player, RegistryFriendlyByteBuf extra) {
        this(id, player, new SimpleContainer(DEVICE_SLOTS), extra.readBlockPos(), null, extra.readUUID(),
            null, null, null, null, extra.readBoolean());
    }

    public NuclearReactorMenu(int id, Inventory player, NuclearReactorController controller, BlockPos accessPos,
                              UUID session, NuclearReactorControls.AccessPoint access) {
        this(id, player, controller.inventory(), controller.getBlockPos(), accessPos, session,
            controller.binding(), access, (ServerLevel) controller.getLevel(), controller, accessPos.equals(controller.getBlockPos()));
    }

    private NuclearReactorMenu(int id, Inventory player, Container contents, BlockPos controllerPos, BlockPos accessPos,
                               UUID session, NuclearReactorBinding binding, NuclearReactorControls.AccessPoint access,
                               ServerLevel world, NuclearReactorController viewOwner, boolean inventoryAccess) {
        super(NuclearReactorContent.MENU.get(), id);
        this.playerInventory = player;
        this.controllerPos = controllerPos.immutable();
        this.accessPos = accessPos == null ? null : accessPos.immutable();
        this.session = session;
        this.binding = binding;
        this.access = access;
        this.world = world;
        this.viewOwner = viewOwner;
        if (!inventoryAccess) return;
        // Slot indices are stable. The projected view assigns their positions.
        addSlot(new Slot(contents, NuclearReactorInventory.FUEL, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return (viewOwner == null || viewOwner.canAutomate()) && NuclearReactorInventory.fuelGrade(stack) > 0;
            }
        });
        addSlot(new Slot(contents, NuclearReactorInventory.SPENT, 0, 0) {
            @Override
            public boolean mayPlace(ItemStack stack) { return false; }
        });
        addStandardInventorySlots(player, 0, 0);
    }

    public static OptionalInt open(ServerPlayer player, BlockPos accessPos, NuclearReactorBinding target,
                                   NuclearReactorControls.AccessPoint access) {
        var controller = NuclearReactorControls.linked(player.level(), accessPos, target);
        if (controller == null || !controller.authorized(player) || !nearAccess(player, accessPos)
            || !access.matches(player.level(), accessPos, target)) return OptionalInt.empty();

        UUID session = UUID.randomUUID();
        return player.openMenu(new SimpleMenuProvider(
            (id, inventory, ignored) -> new NuclearReactorMenu(id, inventory, controller, accessPos, session, access),
            Component.translatable("block.eln.nuclear_reactor")), buf -> {
                buf.writeBlockPos(target.position());
                buf.writeUUID(session);
                buf.writeBoolean(accessPos.equals(target.position()));
            });
    }

    public UUID session() { return session; }
    public BlockPos controllerPos() { return controllerPos; }

    public NuclearReactorStatus status() {
        var level = playerInventory.player.level();
        if (level instanceof ServerLevel server) return NuclearReactorControls.read(server, accessPos, binding);
        if (level.getBlockEntity(controllerPos) instanceof NuclearReactorController controller) return controller.status();
        return NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF);
    }

    @Override
    public boolean stillValid(Player player) {
        return world == null || (player instanceof ServerPlayer server && controller(server) != null);
    }

    NuclearReactorController controller(ServerPlayer player) {
        if (world == null || world != player.level() || binding == null || !nearAccess(player, accessPos)) return null;
        var target = NuclearReactorControls.linked(world, accessPos, binding);
        return target != null && target == viewOwner && target.authorized(player) && access.matches(world, accessPos, binding) ? target : null;
    }

    private static boolean nearAccess(ServerPlayer player, BlockPos pos) {
        return player.distanceToSqr(Vec3.atCenterOf(pos)) <= NuclearReactorControls.MENU_DISTANCE * NuclearReactorControls.MENU_DISTANCE
            && player.level().mayInteract(player, pos);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (index >= DEVICE_SLOTS && !slots.get(NuclearReactorInventory.FUEL).mayPlace(stack)) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved = index < DEVICE_SLOTS
            ? moveItemStackTo(stack, DEVICE_SLOTS, slots.size(), true)
            : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
