package mods.eln.nuclear.hazard;

import com.google.gson.JsonParser;
import mods.eln.gui.layout.Layout;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class NuclearWasteMenu extends AbstractContainerMenu {
    private static final int FIRST_PLAYER_SLOT = 1;
    private final NuclearWasteBin bin;
    private final @Nullable NuclearWasteLockerEntity owner;

    public NuclearWasteMenu(@Nullable MenuType<?> type, int id, NuclearWasteBin bin, NuclearWasteSlot chamber,
                            List<Slot> playerSlots) {
        this(type, id, bin, chamber, playerSlots, null);
    }

    private NuclearWasteMenu(@Nullable MenuType<?> type, int id, NuclearWasteBin bin, NuclearWasteSlot chamber,
                             List<Slot> playerSlots, @Nullable NuclearWasteLockerEntity owner) {
        super(type, id);
        if (playerSlots.size() != 36 || chamber.container != bin) {
            throw new IllegalArgumentException("Waste locker requires its chamber and 36 player slots");
        }
        this.bin = bin;
        this.owner = owner;
        addSlot(chamber);
        playerSlots.forEach(this::addSlot);
    }

    public NuclearWasteMenu(int id, Inventory inventory) {
        this(id, inventory, new NuclearWasteBin(() -> true, () -> {}), null);
    }

    NuclearWasteMenu(int id, Inventory inventory, NuclearWasteBin bin, @Nullable NuclearWasteLockerEntity owner) {
        this(NuclearWasteLockerContent.MENU.get(), id, bin, chamber(bin), playerSlots(inventory), owner);
    }

    private static NuclearWasteSlot chamber(NuclearWasteBin bin) {
        // The authored widget named spent represents native menu slot 0.
        var rect = layout().get("slot", "spent");
        return new NuclearWasteSlot(bin, rect.x() + 1, rect.y() + 1);
    }

    private static List<Slot> playerSlots(Inventory inventory) {
        var rect = layout().get("inventory", "");
        var slots = new ArrayList<Slot>(36);
        int x = rect.x() + 1;
        int y = rect.y() + 1;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slots.add(new Slot(inventory, 9 + row * 9 + col, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) slots.add(new Slot(inventory, col, x + col * 18, y + 58));
        return slots;
    }

    public static Layout.Result layout() {
        return AuthoredLayout.VALUE;
    }

    private static final class AuthoredLayout {
        private static final Layout.Result VALUE = load();

        private static Layout.Result load() {
            String path = "/assets/eln/gui/nuclear_waste_locker.json";
            try (var reader = new InputStreamReader(Objects.requireNonNull(NuclearWasteMenu.class.getResourceAsStream(path), path),
                StandardCharsets.UTF_8)) {
                return Layout.layout(JsonParser.parseReader(reader).getAsJsonObject(), text -> 0);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot read waste locker layout", e);
            }
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return bin.available() && (owner == null || owner.canOpen(player));
    }

    private boolean canMove(Player player) {
        return stillValid(player) && !bin.transferring() && (owner == null || player.containerMenu == this);
    }

    @Override
    public void clicked(int index, int button, ContainerInput input, Player player) {
        if (canMove(player)) super.clicked(index, button, input, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!canMove(player) || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player)) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        if (index >= FIRST_PLAYER_SLOT && !slots.getFirst().mayPlace(stack)) return ItemStack.EMPTY;
        ItemStack original = stack.copy();
        boolean moved = index < FIRST_PLAYER_SLOT
            ? moveItemStackTo(stack, FIRST_PLAYER_SLOT, slots.size(), true)
            : moveItemStackTo(stack, 0, FIRST_PLAYER_SLOT, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }
}
