package mods.eln.nuclear;

import mods.eln.fluid.GhostPortHost;
import mods.eln.sim.fluid.FluidDevice.FluidPort;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.List;

/** A physical reservation with only the original owner's address. No inventory, work or fluid state lives here. */
public final class NuclearReactorFragment extends BlockEntity implements GhostPortHost {
    private NuclearReactorBinding binding;

    NuclearReactorFragment(BlockPos pos, BlockState state) {
        super(NuclearReactorContent.FRAGMENT_TYPE.get(), pos, state);
    }

    void bind(NuclearReactorBinding owner) {
        if (binding != null) throw new IllegalStateException("Fragment already bound");
        binding = owner;
        setChanged();
    }

    public NuclearReactorBinding binding() { return binding; }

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

    @Override
    public List<FluidPort> portsAt(long pos) {
        if (worldPosition.asLong() != pos || !(level instanceof ServerLevel server)) return List.of();
        var controller = NuclearReactorController.resolve(server, binding);
        return controller != null && controller.claims(worldPosition) ? controller.portsAt(pos) : List.of();
    }
}
