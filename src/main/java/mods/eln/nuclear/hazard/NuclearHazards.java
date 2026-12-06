package mods.eln.nuclear.hazard;

import io.netty.buffer.ByteBuf;
import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.network.BuildInfo;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.NuclearReactorController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.List;
import java.util.function.Supplier;

/** Server sampling and presentation of the expansion's invented game points. */
public final class NuclearHazards {
    private static final NuclearExposure EMPTY = new NuclearExposure(0);
    private static final List<EquipmentSlot> WORN = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST,
        EquipmentSlot.LEGS, EquipmentSlot.FEET);
    public static final TagKey<Item> PROTECTIVE_GEAR = TagKey.create(Registries.ITEM,
        Identifier.fromNamespaceAndPath(Eln.MODID, "nuclear_protective_gear"));
    public static final int GEAR_POINTS = 6;
    private static final NuclearProtection UNPROTECTED = new NuclearProtection(0);
    private static final NuclearProtection PROTECTED = new NuclearProtection(GEAR_POINTS);

    private static final IAttachmentSerializer<NuclearExposure> EXPOSURE_SAVE = new IAttachmentSerializer<>() {
        @Override public NuclearExposure read(IAttachmentHolder holder, ValueInput input) {
            return input.read("value", CompoundTag.CODEC).flatMap(NuclearExposure::read).orElse(EMPTY);
        }

        @Override public boolean write(NuclearExposure exposure, ValueOutput output) {
            if (exposure.points() == 0) return false;
            output.store("value", CompoundTag.CODEC, exposure.write());
            return true;
        }
    };

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
        DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Eln.MODID);
    // NeoForge's initial entity tracking sync does not apply the attachment recipient predicate.
    public static final Supplier<AttachmentType<NuclearExposure>> EXPOSURE = ATTACHMENTS.register("nuclear_exposure",
        () -> AttachmentType.builder(() -> EMPTY).serialize(EXPOSURE_SAVE).copyOnDeath().build());

    private NuclearHazards() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
        bus.addListener(RegisterPayloadHandlersEvent.class, event -> event.registrar(BuildInfo.channelVersion("1"))
            .optional().playToClient(ExposureUpdate.TYPE, ExposureUpdate.CODEC,
                (update, context) -> context.player().setData(EXPOSURE, update.exposure())));
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, NuclearHazards::tick);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, NuclearHazards::syncStoredExposure);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerRespawnEvent.class, NuclearHazards::syncStoredExposure);
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerChangedDimensionEvent.class, NuclearHazards::syncStoredExposure);
        NuclearSandbox.register();
    }

    private static void syncStoredExposure(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            var exposure = player.getExistingDataOrNull(EXPOSURE);
            if (exposure != null) sendExposure(player, exposure);
        }
    }

    private static void sendExposure(ServerPlayer player, NuclearExposure exposure) {
        if (player.connection != null && player.connection.hasChannel(ExposureUpdate.TYPE)) {
            PacketDistributor.sendToPlayer(player, new ExposureUpdate(exposure));
        }
    }

    private static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        // Server tick events still fire while vanilla freezes the world clock.
        if (!server.tickRateManager().runsNormally()) return;
        var settings = ElnConfig.nuclearHazards();
        if (!settings.enabled() || server.overworld().getGameTime() % settings.intervalTicks() != 0) return;
        for (var world : server.getAllLevels()) {
            var data = world.getDataStorage().get(NuclearHazardData.TYPE);
            if (data != null) data.prune(world.getGameTime());
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            applySample(player, settings);
        }
    }

    public static boolean acceptsExposure(GameType mode) {
        return mode == GameType.SURVIVAL || mode == GameType.ADVENTURE;
    }

    public static void applySample(ServerPlayer player, NuclearHazardSettings settings) {
        if (!settings.enabled() || !acceptsExposure(player.gameMode())) return;
        var reading = reading(player.level(), player.blockPosition(), settings);
        if (!reading.available()) return;
        var inventory = player.getInventory();
        int carried = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            carried = Math.max(carried, carriedPoints(inventory.getItem(slot)));
        }
        var prior = player.getData(EXPOSURE);
        var next = nextExposure(prior, Math.min(settings.pointCap(), reading.points() + carried),
            wornProtection(player), settings);
        if (!next.equals(prior)) {
            player.setData(EXPOSURE, next);
            sendExposure(player, next);
        }
    }

    public static NuclearDetectorReading reading(ServerLevel world, BlockPos position, NuclearHazardSettings settings) {
        long tick = Math.max(0, world.getGameTime());
        if (!settings.enabled() || !NuclearReactorController.isLoaded(world, position)) {
            return new NuclearDetectorReading(tick, false, 0);
        }
        var saved = world.getDataStorage().get(NuclearHazardData.TYPE);
        int markers = saved == null ? 0 : saved.sample(world, position, settings);
        int active = NuclearReactorController.sampleActiveHazards(world, position, settings);
        return new NuclearDetectorReading(tick, true, Math.min(settings.pointCap(), active + markers));
    }

    static NuclearExposure nextExposure(NuclearExposure prior, int points, NuclearProtection protection,
                                        NuclearHazardSettings settings) {
        int effective = protection.apply(points);
        int next = prior.points() + (effective == 0 ? -1 : effective);
        return new NuclearExposure(Math.clamp(next, 0, settings.pointCap()));
    }

    static int carriedPoints(ItemStack stack) {
        if (NuclearWasteInputs.accepts(stack)) return stack.is(mods.eln.nuclear.NuclearReactorContent.SANDBOX_DEBRIS.get())
            && ElnConfig.nuclearSandboxContamination() == 0 ? 0 : 6;
        if (stack.is(NuclearContent.FUEL_ASSEMBLY.get()) || stack.is(NuclearContent.FUEL_ROD.get())) {
            return 2 * NuclearGrade.read(stack).orElse(0);
        }
        return 0;
    }

    public static NuclearProtection wornProtection(ServerPlayer player) {
        for (var slot : WORN) {
            if (player.getItemBySlot(slot).is(PROTECTIVE_GEAR)) return PROTECTED;
        }
        return UNPROTECTED;
    }

    public static boolean recordFailure(ServerLevel world, NuclearReactorBinding binding, NuclearHazardSettings settings) {
        if (!settings.enabled() || !settings.failureMarkers()) return false;
        var reactor = NuclearReactorController.resolve(world, binding);
        if (reactor == null || !reactor.hasFailed()) return false;
        return world.getDataStorage().computeIfAbsent(NuclearHazardData.TYPE)
            .latch(binding, Math.max(0, world.getGameTime()), settings);
    }

    record ExposureUpdate(NuclearExposure exposure) implements CustomPacketPayload {
        static final Type<ExposureUpdate> TYPE = new Type<>(Identifier.fromNamespaceAndPath(Eln.MODID, "nuclear_exposure_update"));
        static final StreamCodec<ByteBuf, ExposureUpdate> CODEC = ByteBufCodecs.VAR_INT.map(
            points -> new ExposureUpdate(new NuclearExposure(points)), update -> update.exposure().points());

        @Override public Type<ExposureUpdate> type() { return TYPE; }
    }
}
