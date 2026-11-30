package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Objects;

/** The address is persistent. The published snapshot is local to this panel's tracking clients. */
public final class NuclearPanelEntity extends BlockEntity {
    static final NuclearReactorStatus UNAVAILABLE = NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF);
    private NuclearReactorBinding target;
    private NuclearReactorStatus status = UNAVAILABLE;
    private final long[] pressUntil = new long[2];

    NuclearPanelEntity(BlockPos pos, BlockState state) {
        super(NuclearReactorContent.PANEL_TYPE.get(), pos, state);
    }

    public NuclearReactorBinding target() { return target; }
    public NuclearReactorStatus status() { return status; }
    public boolean console() { return getBlockState().is(NuclearReactorContent.CONTROL_PANEL.get()); }

    void bind(NuclearReactorBinding binding) {
        target = binding;
        setChanged();
        serverTick();
    }

    boolean matches(ServerLevel server, BlockPos pos, NuclearReactorBinding binding) {
        return isPresent(server, pos) && Objects.equals(target, binding);
    }

    boolean isPresent(ServerLevel server, BlockPos pos) {
        return console() && !isRemoved() && NuclearReactorController.loadedEntity(server, pos) == this;
    }

    void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        var next = NuclearReactorControls.read(server, worldPosition, target);
        if (next.equals(status)) return;
        status = next;
        server.getChunkSource().blockChanged(worldPosition);
    }

    public void press(NuclearReactorControls.Action action) {
        pressUntil[action.wireId()] = System.nanoTime() + 150_000_000L;
    }

    public boolean pressed(NuclearReactorControls.Action action, long now) {
        return pressUntil[action.wireId()] != 0 && pressUntil[action.wireId()] - now > 0;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (target != null) output.store("target", NuclearReactorBinding.CODEC, target);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        target = input.read("target", NuclearReactorBinding.CODEC).orElse(null);
        status = UNAVAILABLE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        NuclearReactorStatus.CODEC.encodeStart(NbtOps.INSTANCE, status).result()
            .ifPresent(encoded -> tag.put("status", encoded));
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
        status = input.read("status", NuclearReactorStatus.CODEC).orElse(UNAVAILABLE);
    }
}
