package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Objects;
import java.util.UUID;

/** The address is persistent. The published snapshot is local to this panel's tracking clients. */
public final class NuclearPanelEntity extends BlockEntity {
    static final NuclearReactorStatus UNAVAILABLE = NuclearReactorStatus.unavailable(false, NuclearReactorState.OFF);
    enum Link {
        UNLINKED("unlinked"), WRONG_DIMENSION("wrong_dimension"), OUT_OF_RANGE("out_of_range"),
        UNAVAILABLE("unavailable"), LINKED("linked");

        final String key;
        Link(String key) { this.key = key; }

        static Link read(String key) {
            for (var value : values()) if (value.key.equals(key)) return value;
            return UNLINKED;
        }

        Component text() { return Component.translatable("eln.nuclear.link." + key); }
    }

    private NuclearReactorBinding target;
    private UUID installer;
    private Link link = Link.UNLINKED;
    private NuclearDisplayState display = NuclearDisplayState.UNAVAILABLE;
    private NuclearReactorStatus status = UNAVAILABLE;
    private final long[] pressUntil = new long[2];

    NuclearPanelEntity(BlockPos pos, BlockState state) {
        super(NuclearReactorContent.PANEL_TYPE.get(), pos, state);
    }

    public NuclearReactorBinding target() { return target; }
    public NuclearReactorStatus status() { return status; }
    Link link() { return link; }
    NuclearDisplayState display() { return display; }

    Component feedback(ServerPlayer player) {
        Component state = link == Link.LINKED ? display.text() : link.text();
        return target != null && canManage(player)
            ? Component.translatable("eln.nuclear.link.report", state, NuclearPanelItem.address(target)) : state;
    }

    void installedBy(UUID player) {
        installer = player;
        setChanged();
    }

    boolean canManage(ServerPlayer player) {
        var world = player.level();
        if (level != world || player.isSpectator() || !NuclearReactorMenu.nearAccess(player, worldPosition)
            || NuclearReactorController.loadedEntity(world, worldPosition) != this) return false;
        if (player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) return true;
        if (installer != null) return installer.equals(player.getUUID());
        var current = NuclearReactorController.resolve(world, target);
        return target == null || current != null && current.authorized(player);
    }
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
        var controller = NuclearReactorControls.linked(server, worldPosition, target);
        var next = controller == null ? UNAVAILABLE : controller.status();
        var nextDisplay = controller == null ? NuclearDisplayState.UNAVAILABLE : controller.display();
        Link nextLink;
        if (target == null) nextLink = Link.UNLINKED;
        else if (!target.dimension().equals(server.dimension().identifier())) nextLink = Link.WRONG_DIMENSION;
        else if (target.position().distSqr(worldPosition) > NuclearReactorControls.MAX_LINK_DISTANCE
            * NuclearReactorControls.MAX_LINK_DISTANCE) nextLink = Link.OUT_OF_RANGE;
        else nextLink = next.available() ? Link.LINKED : Link.UNAVAILABLE;
        if (next.equals(status) && nextLink == link && nextDisplay == display) return;
        status = next;
        display = nextDisplay;
        link = nextLink;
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
        if (installer != null) output.store("installer", UUIDUtil.CODEC, installer);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        target = input.read("target", NuclearReactorBinding.CODEC).orElse(null);
        installer = input.read("installer", UUIDUtil.CODEC).orElse(null);
        link = target == null ? Link.UNLINKED : Link.UNAVAILABLE;
        status = UNAVAILABLE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putString("link_state", link.key);
        tag.putString("display_state", display.key());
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
        link = Link.read(input.getStringOr("link_state", "unlinked"));
        display = NuclearDisplayState.read(input.getStringOr("display_state", "unavailable"));
    }
}
