package mods.eln.nuclear.hazard;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.nuclear.NuclearReactorController;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.NuclearReactorContent;
import mods.eln.sound.ElnSounds;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.UUID;
import java.util.Optional;

/** Presentation and bounded world effects for the opt-in fictional reactor game event. */
public final class NuclearSandbox {
    public static final int MAX_BLOCKS = 8;
    public static final int DAMAGE_RADIUS = 3;
    private static final TagKey<Block> BREAKABLE = TagKey.create(Registries.BLOCK,
        Identifier.fromNamespaceAndPath(Eln.MODID, "nuclear_sandbox_breakable"));

    private NuclearSandbox() { }

    static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> {
            var status = Commands.literal("status").executes(context -> {
                context.getSource().sendSuccess(() -> Component.literal(String.join(", ",
                    java.util.stream.IntStream.range(0, EFFECTS.length)
                        .mapToObj(bit -> EFFECTS[bit] + "=" + ((enabledEffects() & 1 << bit) != 0)).toList())), false);
                return 1;
            }).then(Commands.argument("at", BlockPosArgument.blockPos()).executes(NuclearSandbox::statusAt));
            var exposure = Commands.literal("exposure").then(Commands.argument("at", BlockPosArgument.blockPos()).executes(context -> {
                var reading = NuclearHazards.reading(context.getSource().getLevel(),
                    BlockPosArgument.getBlockPos(context, "at"), ElnConfig.nuclearHazards());
                context.getSource().sendSuccess(() -> Component.literal(reading.available()
                    ? "Ambient exposure " + reading.points() + " points" : "Ambient reading unavailable"), false);
                return reading.points();
            }));
            var clear = Commands.literal("clearMarker").then(Commands.argument("identity", StringArgumentType.word())
                .executes(NuclearSandbox::clearMarker));
            event.getDispatcher().register(Commands.literal("eln").then(Commands.literal("reactorSandbox")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(status).then(exposure).then(clear)));
        });
    }

    private static int statusAt(CommandContext<CommandSourceStack> context) {
        var world = context.getSource().getLevel();
        var at = BlockPosArgument.getBlockPos(context, "at");
        if (!NuclearReactorController.isLoaded(world, at)
            || !(world.getBlockEntity(at) instanceof NuclearReactorController controller)) {
            context.getSource().sendFailure(Component.literal("No loaded reactor controller at that position."));
            return 0;
        }
        context.getSource().sendSuccess(controller::sandboxStatus, false);
        return 1;
    }

    private static int clearMarker(CommandContext<CommandSourceStack> context) {
        UUID identity;
        try {
            identity = UUID.fromString(StringArgumentType.getString(context, "identity"));
        } catch (IllegalArgumentException invalid) {
            context.getSource().sendFailure(Component.literal("Use the reactor identity from sandbox status."));
            return 0;
        }
        var data = context.getSource().getLevel().getDataStorage().get(NuclearHazardData.TYPE);
        if (data == null || !data.clearMarker(identity, context.getSource().getLevel().getGameTime())) {
            context.getSource().sendFailure(Component.literal("No active marker for that reactor in this level."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Cleared the reactor's fictional marker."), true);
        return 1;
    }

    public static final String[] EFFECTS = { "Manual Sandbox", "Chassis damage", "Instability", "Meltdown",
        "Blast effects", "Block destruction", "Contamination", "Entity effects", "Housing destruction", "Debris" };

    public static int enabledEffects() {
        return (ElnConfig.nuclearSandbox() ? 1 : 0) | (ElnConfig.nuclearSandboxDamage() ? 2 : 0)
            | (ElnConfig.nuclearSandboxInstability() ? 4 : 0) | (ElnConfig.nuclearSandboxMeltdown() ? 8 : 0)
            | (ElnConfig.nuclearSandboxBlast() ? 16 : 0) | (ElnConfig.nuclearSandboxBlocks() > 0 ? 32 : 0)
            | (ElnConfig.nuclearSandboxContamination() > 0 ? 64 : 0) | (ElnConfig.nuclearSandboxEntityDamage() > 0 ? 128 : 0)
            | (ElnConfig.nuclearSandboxHousing() ? 256 : 0) | (ElnConfig.nuclearSandboxDebris() > 0 ? 512 : 0);
    }

    public static boolean recordContamination(ServerLevel world, NuclearReactorBinding binding) {
        int lifetime = ElnConfig.nuclearSandboxContamination();
        return lifetime > 0 && world.getDataStorage().computeIfAbsent(NuclearHazardData.TYPE)
            .latch(binding, world.getGameTime(), ElnConfig.nuclearHazards(), world.getGameTime() + lifetime);
    }

    public static boolean clearContamination(ServerLevel world, NuclearReactorBinding binding) {
        var data = world.getDataStorage().get(NuclearHazardData.TYPE);
        return data != null && data.clearTemporaryMarker(binding.identity(), world.getGameTime());
    }

    public static boolean mayRemove(ServerLevel world, net.minecraft.world.entity.player.Player player, BlockPos at) {
        return NuclearReactorController.isLoaded(world, at) && world.mayInteract(player, at)
            && !NeoForge.EVENT_BUS.post(new BreakBlockEvent(world, at, world.getBlockState(at), player)).isCanceled();
    }

    /** The board's warning and critical levels also have a local reactor cue in sandbox mode. */
    public static void warn(ServerLevel world, BlockPos pos, NuclearSandboxSequence.Stage stage, boolean entered) {
        boolean critical = stage.ordinal() >= NuclearSandboxSequence.Stage.CRITICAL.ordinal();
        boolean melting = stage == NuclearSandboxSequence.Stage.MELTDOWN;
        double x = pos.getX() + .5, y = pos.getY() + 2.9, z = pos.getZ() + .5;
        world.sendParticles(ParticleTypes.CLOUD, x, y, z, critical ? 14 : 5, .45, .18, .45, .04);
        if (critical) world.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 8, .5, .3, .5, .02);
        if (melting) world.sendParticles(ParticleTypes.SMOKE, x, y - .8, z, 20, .95, .45, .95, .04);
        if (entered || critical) world.playSound(null, pos, ElnSounds.event("eln:nuclear_control_alarm"),
            SoundSource.BLOCKS, critical ? .95f : .55f, critical ? 1.22f : .8f);
    }

    public record Effects(boolean blast, int decorations, int debris, int entities) { }

    public static Effects meltdown(ServerLevel world, BlockPos pos, UUID owner) {
        double x = pos.getX() + .5, y = pos.getY() + 2.65, z = pos.getZ() + .5;
        world.sendParticles(ParticleTypes.CLOUD, x, y, z, 60, .9, .5, .9, .14);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 32, .9, .65, .9, .05);
        world.playSound(null, pos, ElnSounds.event("eln:nuclear_control_alarm"), SoundSource.BLOCKS, 1, .65f);
        boolean blast = ElnConfig.nuclearSandboxBlast();
        if (blast) {
            int radius = ElnConfig.nuclearSandboxBlastRadius();
            var center = new Vec3(x, y, z);
            // Vanilla explosion presentation. The bounded, permission-checked effects below are the only world edits.
            var packet = new ClientboundExplodePacket(center, radius, 0, Optional.empty(),
                radius > 1 ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION,
                SoundEvents.GENERIC_EXPLODE, WeightedList.of(), true);
            for (var player : world.players()) {
                if (player.connection != null && player.distanceToSqr(center) < 64 * 64) player.connection.send(packet);
            }
            world.sendParticles(ParticleTypes.POOF, x, y - .4, z, radius * 16, radius * .35, .25, radius * .35, .19);
            world.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, x, y - .3, z, radius * 6, .75, .45, .75, .04);
        }
        int pieces = ElnConfig.nuclearSandboxDebris();
        int spawned = 0;
        for (int piece = 0; piece < pieces; piece++) {
            double angle = piece * 2 * Math.PI / pieces;
            var debris = new ItemEntity(world, x, y + .45, z, NuclearReactorContent.SANDBOX_DEBRIS.toStack());
            debris.setDeltaMovement(new Vec3(.28 * Math.cos(angle), .21, .28 * Math.sin(angle)));
            debris.setDefaultPickUpDelay();
            if (world.addFreshEntity(debris)) spawned++;
        }
        int damage = ElnConfig.nuclearSandboxEntityDamage();
        int hurt = 0;
        if (damage > 0) {
            var center = Vec3.atCenterOf(pos).add(0, 1, 0);
            var entities = world.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, 8, 8, 8),
                ent -> ent.distanceToSqr(center) <= 16 && !ent.isSpectator());
            for (int i = 0; i < Math.min(entities.size(), 32); i++) {
                var entity = entities.get(i);
                if (entity.hurtServer(world, world.damageSources().magic(), damage)) {
                    hurt++;
                    entity.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 100));
                }
            }
        }
        return new Effects(blast, removeDecorations(world, pos, owner), spawned, hurt);
    }

    private static int removeDecorations(ServerLevel world, BlockPos pos, UUID owner) {
        int limit = ElnConfig.nuclearSandboxBlocks();
        var player = owner == null ? null : world.getPlayerByUUID(owner);
        if (limit <= 0 || player == null || player.isSpectator() || !player.mayBuild()
            || player.blockPosition().distSqr(pos) > 32 * 32) return 0;
        int removed = 0;
        for (var offset : BlockPos.withinManhattan(BlockPos.ZERO, DAMAGE_RADIUS)) {
            int dx = offset.getX(), dy = offset.getY(), dz = offset.getZ();
            // Only sacrificial decoration beyond the footprint and its supports.
            if (dy < 0 || Math.max(Math.abs(dx), Math.abs(dz)) < 2) continue;
            var at = pos.offset(dx, dy, dz);
            if (!world.isInWorldBounds(at) || !NuclearReactorController.isLoaded(world, at) || !world.mayInteract(player, at)) continue;
            var state = world.getBlockState(at);
            if (!state.is(BREAKABLE) || state.hasBlockEntity() || !state.getFluidState().isEmpty()) continue;
            if (NeoForge.EVENT_BUS.post(new BreakBlockEvent(world, at, state, player)).isCanceled()) continue;
            if (world.getBlockState(at) == state && world.removeBlock(at, false)) {
                world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), at.getX() + .5, at.getY() + .5,
                    at.getZ() + .5, 12, .25, .25, .25, .09);
                if (++removed == limit) break;
            }
        }
        return removed;
    }
}
