package mods.eln.nuclear;

import mods.eln.fluid.GhostPortHost;
import mods.eln.sim.fluid.FluidDevice.FluidPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.RangedResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.List;

/** A physical reservation with only the original owner's address. No inventory, work or fluid state lives here. */
public final class NuclearReactorFragment extends BlockEntity implements GhostPortHost {
    private NuclearReactorBinding binding;
    private BlockPos clientOffset;
    private int clientFace = -1;

    NuclearReactorFragment(BlockPos pos, BlockState state) {
        super(NuclearReactorContent.FRAGMENT_TYPE.get(), pos, state);
    }

    void bind(NuclearReactorBinding owner) {
        if (binding != null) throw new IllegalStateException("Fragment already bound");
        binding = owner;
        setChanged();
    }

    public NuclearReactorBinding binding() { return binding; }

    BlockPos cellOffset() {
        return binding == null ? clientOffset : worldPosition.subtract(binding.position());
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        var offset = cellOffset();
        if (offset != null) tag.put("cell", BlockPos.CODEC.encodeStart(NbtOps.INSTANCE, offset).getOrThrow());
        var ports = portsAt(worldPosition.asLong());
        if (!ports.isEmpty()) tag.putInt("port_face", ports.getFirst().face());
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    @Override
    public void onDataPacket(Connection connection, ValueInput input) {
        handleUpdateTag(input);
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        clientOffset = input.read("cell", BlockPos.CODEC).orElse(null);
        clientFace = input.getIntOr("port_face", -1);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (binding != null) output.store("binding", NuclearReactorBinding.CODEC, binding);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        binding = input.read("binding", NuclearReactorBinding.CODEC).orElse(null);
    }

    void serverTick() {
        ServerLevel server = (ServerLevel) level;
        if ((server.getGameTime() + worldPosition.asLong()) % 20 != 0) return;
        if (binding == null || !binding.dimension().equals(server.dimension().identifier())) {
            server.removeBlock(worldPosition, false);
            return;
        }
        if (!NuclearReactorController.isLoaded(server, binding.position())) return;
        var controller = NuclearReactorController.resolve(server, binding);
        if (controller == null || !controller.claims(worldPosition)) server.removeBlock(worldPosition, false);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server && !server.restoringBlockSnapshots) {
            var controller = NuclearReactorController.resolve(server, binding);
            if (controller != null && controller.claims(pos)) controller.invalidate();
        }
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel server) {
            var controller = NuclearReactorController.resolve(server, binding);
            if (controller != null) controller.suspend();
        }
    }

    NuclearReactorController loadedOwner() {
        if (!(level instanceof ServerLevel server) || isRemoved()
            || NuclearReactorController.loadedEntity(server, worldPosition) != this) return null;
        var owner = NuclearReactorController.resolve(server, binding);
        return owner != null && owner.claims(worldPosition) ? owner : null;
    }

    ResourceHandler<ItemResource> automation(Direction side) {
        var owner = loadedOwner();
        if (owner == null || !owner.canAutomate()) return null;
        int slot = owner.footprint().itemSlot(worldPosition, side);
        return slot < 0 ? null : RangedResourceHandler.ofSingleIndex(
            owner.inventory().automation(side, () -> loadedOwner() == owner), slot);
    }

    @Override
    public List<FluidPort> portsAt(long pos) {
        if (worldPosition.asLong() != pos) return List.of();
        if (!(level instanceof ServerLevel server)) {
            // Only routing geometry is published. Client preview ports never participate in the solver.
            return clientFace >= 0 && clientFace < 6 ? List.of(new FluidPort(null, pos, clientFace, 0, 0)) : List.of();
        }
        var controller = NuclearReactorController.resolve(server, binding);
        return controller != null && controller.claims(worldPosition) ? controller.portsAt(pos) : List.of();
    }
}
