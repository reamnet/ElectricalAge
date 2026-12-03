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
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.OptionalInt;
import java.util.Objects;
import java.util.UUID;

/** Server menu and action session. The console uses a slotless view of the same menu type. */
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
    private final NuclearPanelEntity panel;
    private final boolean inventoryAccess;
    private final DataSlot controlAccess = DataSlot.standalone();

    NuclearReactorMenu(int id, Inventory player, RegistryFriendlyByteBuf extra) {
        this(id, player, new SimpleContainer(DEVICE_SLOTS), extra.readBlockPos(), extra.readBlockPos(), extra.readUUID(),
            null, null, null, null, null, extra.readBoolean(), extra.readBoolean());
    }

    public NuclearReactorMenu(int id, Inventory player, NuclearReactorController controller, BlockPos accessPos,
                              UUID session, NuclearReactorControls.AccessPoint access) {
        this(id, player, controller.inventory(), controller.getBlockPos(), accessPos, session,
            controller.binding(), access, (ServerLevel) controller.getLevel(), controller, null,
            accessPos.equals(controller.getBlockPos()), true);
    }

    private NuclearReactorMenu(int id, Inventory player, Container contents, BlockPos controllerPos, BlockPos accessPos,
                               UUID session, NuclearReactorBinding binding, NuclearReactorControls.AccessPoint access,
                               ServerLevel world, NuclearReactorController viewOwner, NuclearPanelEntity panel,
                               boolean inventoryAccess, boolean mayControl) {
        super(NuclearReactorContent.MENU.get(), id);
        this.playerInventory = player;
        this.controllerPos = controllerPos.immutable();
        this.accessPos = accessPos == null ? null : accessPos.immutable();
        this.session = session;
        this.binding = binding;
        this.access = access;
        this.world = world;
        this.viewOwner = viewOwner;
        this.panel = panel;
        this.inventoryAccess = inventoryAccess;
        controlAccess.set(mayControl ? 1 : 0);
        addDataSlot(controlAccess);
        if (!inventoryAccess) return;
        // Slot indices are stable. The projected view assigns their positions.
        addSlot(new Slot(contents, NuclearReactorInventory.FUEL, 18, 84) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return (viewOwner == null || viewOwner.canAutomate() && viewOwner.fuelLoading()) && NuclearReactorInventory.fuelGrade(stack) > 0;
            }
        });
        addSlot(new Slot(contents, NuclearReactorInventory.SPENT, 62, 84) {
            @Override
            public boolean mayPlace(ItemStack stack) { return false; }

            @Override
            public boolean mayPickup(Player player) { return viewOwner == null || viewOwner.wasteExtraction(); }
        });
        addStandardInventorySlots(player, 18, 118);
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
                writeOpenData(buf, target.position(), accessPos, session, accessPos.equals(target.position()), true);
            });
    }

    static OptionalInt openPanel(ServerPlayer player, NuclearPanelEntity panel) {
        var world = player.level();
        var pos = panel.getBlockPos();
        if (!nearAccess(player, pos) || !panel.isPresent(world, pos)) return OptionalInt.empty();
        var target = panel.target();
        var owner = NuclearReactorControls.linked(world, pos, target);
        var session = UUID.randomUUID();
        boolean mayControl = owner != null && owner.authorized(player);
        var targetPos = mayControl ? target.position() : pos;
        return player.openMenu(new SimpleMenuProvider(
            (id, inventory, ignored) -> new NuclearReactorMenu(id, inventory, null, targetPos, pos, session,
                target, panel::matches, world, owner, panel, false, mayControl),
            Component.translatable("block.eln.nuclear_control_panel")),
            buf -> writeOpenData(buf, targetPos, pos, session, false, mayControl));
    }

    private static void writeOpenData(RegistryFriendlyByteBuf buf, BlockPos controllerPos, BlockPos accessPos,
                                      UUID session, boolean inventoryAccess, boolean mayControl) {
        buf.writeBlockPos(controllerPos);
        buf.writeBlockPos(accessPos);
        buf.writeUUID(session);
        buf.writeBoolean(inventoryAccess);
        buf.writeBoolean(mayControl);
    }

    public BlockPos accessPos() { return accessPos; }

    NuclearDisplayState display() {
        if (panel != null) return panel.display();
        return switch (playerInventory.player.level().getBlockEntity(accessPos)) {
            case NuclearReactorController reactor -> reactor.display();
            case NuclearPanelEntity console -> console.display();
            case null, default -> NuclearDisplayState.UNAVAILABLE;
        };
    }

    NuclearPanelEntity.Link linkState() {
        if (panel != null) return panel.link();
        if (playerInventory.player.level().getBlockEntity(accessPos) instanceof NuclearPanelEntity console)
            return console.link();
        return NuclearPanelEntity.Link.UNAVAILABLE;
    }
    public boolean inventoryAccess() { return inventoryAccess; }
    public boolean mayControl() { return controlAccess.get() != 0; }

    @Override
    public void broadcastChanges() {
        if (world != null && playerInventory.player instanceof ServerPlayer player) {
            controlAccess.set(controller(player) == null ? 0 : 1);
        }
        super.broadcastChanges();
    }

    public UUID session() { return session; }
    public BlockPos controllerPos() { return controllerPos; }

    public NuclearReactorStatus status() {
        var level = playerInventory.player.level();
        if (panel != null) return panel.status();
        if (level instanceof ServerLevel server) return NuclearReactorControls.read(server, accessPos, binding);
        var entity = level.getBlockEntity(accessPos);
        if (inventoryAccess && entity instanceof NuclearReactorController controller) return controller.status();
        if (!inventoryAccess && entity instanceof NuclearPanelEntity console && console.console()) return console.status();
        return NuclearPanelEntity.UNAVAILABLE;
    }

    @Override
    public boolean stillValid(Player player) {
        if (world == null) return true;
        if (!(player instanceof ServerPlayer server) || world != server.level() || !nearAccess(server, accessPos)) return false;
        if (panel != null) return panel.isPresent(world, accessPos) && Objects.equals(panel.target(), binding);
        return controller(server) != null;
    }

    NuclearReactorController controller(ServerPlayer player) {
        if (world == null || world != player.level() || binding == null || !nearAccess(player, accessPos)) return null;
        var target = NuclearReactorControls.linked(world, accessPos, binding);
        return target != null && target == viewOwner && target.authorized(player) && access.matches(world, accessPos, binding) ? target : null;
    }

    static boolean nearAccess(ServerPlayer player, BlockPos pos) {
        return player.distanceToSqr(Vec3.atCenterOf(pos)) <= NuclearReactorControls.MENU_DISTANCE * NuclearReactorControls.MENU_DISTANCE
            && player.level().mayInteract(player, pos);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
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
