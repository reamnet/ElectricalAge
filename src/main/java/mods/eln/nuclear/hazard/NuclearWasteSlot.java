package mods.eln.nuclear.hazard;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class NuclearWasteSlot extends Slot {
    private final NuclearWasteBin bin;

    public NuclearWasteSlot(NuclearWasteBin bin, int x, int y) {
        super(bin, NuclearWasteBin.CHAMBER, x, y);
        this.bin = bin;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return !bin.transferring() && bin.canPlaceItem(getSlotIndex(), stack);
    }

    @Override
    public boolean mayPickup(Player player) {
        return bin.available() && !bin.transferring();
    }
}
