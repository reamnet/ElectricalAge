package mods.eln.gametest.cases;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import mods.eln.gametest.TestContext;
import mods.eln.nuclear.NuclearContent;
import mods.eln.nuclear.NuclearGrade;
import mods.eln.nuclear.NuclearLang;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.hazard.NuclearDetectorReading;
import mods.eln.nuclear.hazard.NuclearDosimeterText;
import mods.eln.nuclear.hazard.NuclearExposure;
import mods.eln.nuclear.hazard.NuclearHazardData;
import mods.eln.nuclear.hazard.NuclearHazardEquipment;
import mods.eln.nuclear.hazard.NuclearHazardSettings;
import mods.eln.nuclear.hazard.NuclearHazards;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

final class NuclearHazardFixtures {
    private NuclearHazardFixtures() {}

    static void language(TestContext ctx, NuclearDetectorReading available, NuclearDetectorReading unavailable) {
        var zero = (TranslatableContents) NuclearDosimeterText.reading(available).getContents();
        var off = (TranslatableContents) NuclearDosimeterText.reading(unavailable).getContents();
        String points = NuclearLang.EN_US.get(zero.getKey());
        String unknown = NuclearLang.EN_US.get(off.getKey());
        ctx.check("qwen equipment-language-keys",
            Arrays.equals(zero.getArgs(), new Object[]{0}) && points.contains("%s") && points.contains("points")
                && off.getArgs().length == 0 && unknown.chars().noneMatch(c -> Character.isDigit(c) || c == '%'), "");
    }

    static void framing(TestContext ctx, ServerPlayer player, NuclearDetectorReading reading) {
        var prior = player.getData(NuclearHazards.EXPOSURE);
        var buf = Unpooled.buffer();
        var corrupt = Unpooled.buffer();
        try {
            NuclearDetectorReading.STREAM_CODEC.encode(buf, reading);
            boolean roundTrip = buf.readableBytes() == 13 && reading.equals(NuclearDetectorReading.STREAM_CODEC.decode(buf));
            var zero = new NuclearDetectorReading(reading.sampledAt(), true, 0);
            NuclearDetectorReading.STREAM_CODEC.encode(buf, zero);
            boolean availableZero = zero.equals(NuclearDetectorReading.STREAM_CODEC.decode(buf));
            corrupt.writeLong(reading.sampledAt()).writeBoolean(false).writeInt(1);
            boolean refused = false;
            try {
                NuclearDetectorReading.STREAM_CODEC.decode(corrupt);
            } catch (IllegalArgumentException expected) {
                refused = true;
            }
            ctx.check("qwen dosimeter-packet-boundary", roundTrip && refused && availableZero
                && prior.equals(player.getData(NuclearHazards.EXPOSURE)), "");
        } finally {
            corrupt.release();
            buf.release();
        }
    }

    static void nativeDosimeter(TestContext ctx, ServerPlayer source) {
        var player = ctx.listener();
        var peer = ctx.listener();
        var item = NuclearHazardEquipment.DOSIMETER.get();
        for (var viewer : List.of(player, peer)) {
            viewer.setPos(source.position());
            viewer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
            viewer.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(item));
        }
        var before = ctx.level().getDataStorage().get(NuclearHazardData.TYPE);
        int markers = before == null ? 0 : before.size();
        boolean first = item.use(ctx.level(), player, InteractionHand.MAIN_HAND) == InteractionResult.SUCCESS;
        boolean shared = item.use(ctx.level(), player, InteractionHand.OFF_HAND) == InteractionResult.PASS;
        boolean independent = peer.actionBar.isEmpty()
            && item.use(ctx.level(), peer, InteractionHand.OFF_HAND) == InteractionResult.SUCCESS;
        for (int tick = 0; tick < 19; tick++) player.getCooldowns().tick();
        boolean beforeExpiry = item.use(ctx.level(), player, InteractionHand.OFF_HAND) == InteractionResult.PASS;
        player.getCooldowns().tick();
        boolean expiry = item.use(ctx.level(), player, InteractionHand.OFF_HAND) == InteractionResult.SUCCESS;
        var after = ctx.level().getDataStorage().get(NuclearHazardData.TYPE);
        ctx.check("native dosimeter uses one cooldown across hands and independently across players",
            first && shared && independent && beforeExpiry && expiry && player.actionBar.size() == 2 && peer.actionBar.size() == 1
                && player.getData(NuclearHazards.EXPOSURE).points() == 0 && peer.getData(NuclearHazards.EXPOSURE).points() == 0
                && player.getMainHandItem().getCount() == 1 && player.getOffhandItem().getCount() == 1
                && (after == null ? 0 : after.size()) == markers, "");
    }

    static void playerSave(TestContext ctx, ServerPlayer original) {
        var registries = ctx.level().registryAccess();
        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        original.saveWithoutId(out);
        var tag = out.buildResult();
        var saved = tag.getCompoundOrEmpty("neoforge:attachments").getCompoundOrEmpty("eln:nuclear_exposure")
            .getCompoundOrEmpty("value");
        var reloaded = ctx.listener();
        reloaded.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
        var corrupt = tag.copy();
        corrupt.getCompound("neoforge:attachments").orElseThrow().getCompound("eln:nuclear_exposure").orElseThrow()
            .getCompound("value").orElseThrow().putString("points", "6");
        var empty = ctx.listener();
        empty.load(TagValueInput.create(ProblemReporter.DISCARDING, registries, corrupt));
        ctx.check("qwen exposure-player-save",
            saved.getIntOr("version", 0) == 1 && saved.getIntOr("points", 0) == 6
                && reloaded.getData(NuclearHazards.EXPOSURE).points() == 6
                && original.getData(NuclearHazards.EXPOSURE).points() == 6
                && empty.getData(NuclearHazards.EXPOSURE).points() == 0, saved.toString());
    }

    static void gameModes(TestContext ctx, Vec3 pos, int points, NuclearHazardSettings settings) {
        boolean correct = points > 0;
        for (var mode : GameType.values()) {
            var player = new FakePlayer(ctx.level(), new GameProfile(UUID.randomUUID(), "mode_" + mode.getName())) {
                @Override public GameType gameMode() { return mode; }
            };
            player.setPos(pos);
            player.setData(NuclearHazards.EXPOSURE, new NuclearExposure(10));
            NuclearHazards.applySample(player, settings);
            int expected = mode == GameType.SURVIVAL || mode == GameType.ADVENTURE ? 10 + points : 10;
            correct &= player.getData(NuclearHazards.EXPOSURE).points() == expected;
        }
        ctx.check("qwen exposure-game-modes", correct, "");
    }

    static void vest(TestContext ctx, Vec3 pos, int points, NuclearHazardSettings settings) {
        var player = ctx.listener();
        player.setPos(pos);
        var vest = NuclearHazardEquipment.VEST.toStack();
        player.setData(NuclearHazards.EXPOSURE, new NuclearExposure(5));
        player.getInventory().setItem(0, vest);
        boolean carried = NuclearHazards.wornProtection(player).rating() == 0;
        player.getInventory().setItem(0, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, vest);
        boolean equipped = player.getItemBySlot(EquipmentSlot.CHEST) == vest
            && NuclearHazards.wornProtection(player).rating() == NuclearHazards.GEAR_POINTS;
        NuclearHazards.applySample(player, settings);
        boolean covered = points > 0 && points < NuclearHazards.GEAR_POINTS
            && player.getData(NuclearHazards.EXPOSURE).points() == 4;
        var stack = NuclearContent.FUEL_ROD.toStack();
        stack.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
        player.getInventory().setItem(0, stack);
        NuclearHazards.applySample(player, settings);
        boolean excess = player.getData(NuclearHazards.EXPOSURE).points() == 4 + points;
        int ambientWorn = NuclearHazards.reading(ctx.level(), player.blockPosition(), settings).points();
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        boolean removed = NuclearHazards.wornProtection(player).rating() == 0;
        player.setItemSlot(EquipmentSlot.CHEST, Items.LEATHER_CHESTPLATE.getDefaultInstance());
        boolean ordinary = NuclearHazards.wornProtection(player).rating() == 0;
        ctx.check("qwen vest-native-integration", carried && equipped && covered && excess && removed && ordinary
            && ambientWorn == points && ambientWorn == NuclearHazards.reading(ctx.level(), player.blockPosition(), settings).points(), "");
    }

    static void bounds(TestContext ctx, BlockPos origin, NuclearHazardSettings settings) {
        var world = ctx.level();
        var low = new NuclearHazardSettings(true, true, 20, 1, 0);
        var uncapped = NuclearHazards.reading(world, origin, settings);
        var on = NuclearHazards.reading(world, origin, low);
        var away = NuclearHazards.reading(world, origin.east(), low);
        var player = ctx.listener();
        player.setPos(Vec3.atCenterOf(origin));
        var carried = NuclearContent.FUEL_ROD.toStack();
        carried.set(NuclearGrade.COMPONENT.get(), NuclearGrade.MAX);
        player.getInventory().setItem(0, carried);
        player.setData(NuclearHazards.EXPOSURE, new NuclearExposure(50));
        NuclearHazards.applySample(player, NuclearHazardSettings.DEFAULT);
        boolean disabled = player.getData(NuclearHazards.EXPOSURE).points() == 50;
        NuclearHazards.applySample(player, low);
        ctx.check("qwen hazard-runtime-bounds", uncapped.available() && uncapped.points() > 1
            && on.available() && on.points() == 1 && away.available() && away.points() == 0
            && disabled && player.getData(NuclearHazards.EXPOSURE).points() == 1,
            "normal=" + uncapped + " at origin=" + on + " one block away=" + away);
    }

    static void markers(TestContext ctx, BlockPos pos, NuclearReactorBinding binding, NuclearHazardData data,
                        NuclearHazardSettings settings) {
        var world = ctx.level();
        var receipt = data.receipt(binding.identity());
        int size = data.size();
        boolean duplicate = NuclearHazards.recordFailure(world, binding, settings);
        ctx.check("qwen marker-persisted-cap", receipt != null && !duplicate && receipt.equals(data.receipt(binding.identity()))
            && data.size() == size, String.valueOf(receipt));

        var nether = Objects.requireNonNull(world.getServer().getLevel(Level.NETHER), "Fixture needs the dedicated Nether");
        var chunks = nether.getChunkSource();
        var chunk = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
        var ready = chunks.addTicketAndLoadWithRadius(TicketType.FORCED, chunk, 2);
        try {
            world.getServer().managedBlock(ready::isDone);
            ready.join();
            ctx.check("qwen marker-cross-dimension", chunks.getChunkNow(chunk.x(), chunk.z()) != null
                && data.sample(world, pos, settings) > 0 && data.sample(nether, pos, settings) == 0
                && receipt.equals(data.receipt(binding.identity())) && data.size() == size, "");
        } finally {
            chunks.removeTicketWithRadius(TicketType.FORCED, chunk, 2);
        }

        boolean cleared = data.clearMarker(binding.identity());
        var encoded = NuclearHazardData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        var decoded = NuclearHazardData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        var reading = NuclearHazards.reading(world, pos, settings);
        ctx.check("qwen marker-receipt-tombstone", cleared && !data.clearMarker(binding.identity())
            && reading.available() && reading.points() == 0 && decoded.sample(world, pos, settings) == 0
            && receipt.equals(decoded.receipt(binding.identity())) && data.size() == size
            && !NuclearHazards.recordFailure(world, binding, settings), reading.toString());
    }
}
