package mods.eln.nuclear.hazard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class NuclearWasteLockerEntity extends BlockEntity implements MenuProvider {
    public static final String CONTENTS_TAG = "waste";
    private final NuclearWasteBin bin = new NuclearWasteBin(this::isCurrent, this::contentsChanged);
    private boolean removing;
    private long capabilityGeneration;

    public NuclearWasteLockerEntity(BlockPos pos, BlockState state) {
        super(NuclearWasteLockerContent.ENTITY.get(), pos, state);
    }

    public NuclearWasteBin bin() {
        return bin;
    }

    private boolean isCurrent() {
        if (removing || isRemoved() || !(level instanceof ServerLevel server) || !server.getServer().isSameThread()) return false;
        var chunk = server.getChunkSource().getChunkNow(worldPosition.getX() >> 4, worldPosition.getZ() >> 4);
        return chunk != null && chunk.getBlockEntities().get(worldPosition) == this
            && chunk.getBlockState(worldPosition).is(NuclearWasteLockerContent.BLOCK.get());
    }

    private void contentsChanged() {
        if (isCurrent()) setChanged();
    }

    WorldlyContainerWrapper automation(Direction side) {
        long generation = capabilityGeneration;
        return new WorldlyContainerWrapper(bin, side) {
            private boolean current() {
                return generation == capabilityGeneration && isCurrent();
            }

            @Override
            public ItemResource getResource(int slot) {
                return current() ? super.getResource(slot) : ItemResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int slot) {
                return current() ? super.getAmountAsLong(slot) : 0;
            }

            @Override
            public long getCapacityAsLong(int slot, ItemResource resource) {
                return current() ? super.getCapacityAsLong(slot, resource) : 0;
            }

            @Override
            public boolean isValid(int slot, ItemResource resource) {
                return current() && super.isValid(slot, resource);
            }

            @Override
            public int insert(int slot, ItemResource resource, int count, TransactionContext transaction) {
                return current() ? super.insert(slot, resource, count, transaction) : 0;
            }

            @Override
            public int extract(int slot, ItemResource resource, int count, TransactionContext transaction) {
                return current() ? super.extract(slot, resource, count, transaction) : 0;
            }
        };
    }

    @Override
    public void setRemoved() {
        capabilityGeneration++;
        super.setRemoved();
    }

    boolean canOpen(Player player) {
        return isCurrent() && player.level() == level && !player.isSpectator()
            && player.isWithinBlockInteractionRange(worldPosition, 0) && level.mayInteract(player, worldPosition);
    }

    void open(ServerPlayer player) {
        if (canOpen(player)) {
            player.openMenu(this);
        }
    }

    @Override
    public NuclearWasteMenu createMenu(int id, Inventory inventory, Player player) {
        return canOpen(player) ? new NuclearWasteMenu(id, inventory, bin, this) : null;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.eln.nuclear_waste_locker");
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.store(CONTENTS_TAG, NuclearWasteContents.CODEC, bin.contents());
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        bin.restore(input.read(CONTENTS_TAG, NuclearWasteContents.CODEC).orElse(NuclearWasteContents.EMPTY));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel server) || server.restoringBlockSnapshots || removing) return;
        removing = true;
        invalidateCapabilities();
        // A reentrant break must release the remainder after the native transaction commits or rolls back.
        if (bin.transferring()) {
            server.getServer().schedule(server.getServer().wrapRunnable(() -> Block.popResource(server, pos, bin.takeForRelease())));
        } else {
            Block.popResource(server, pos, bin.takeForRelease());
        }
    }
}
