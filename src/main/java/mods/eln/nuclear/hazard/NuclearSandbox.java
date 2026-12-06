package mods.eln.nuclear.hazard;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import mods.eln.Eln;
import mods.eln.ElnConfig;
import mods.eln.nuclear.NuclearReactorController;
import mods.eln.sound.ElnSounds;
import net.minecraft.commands.Commands;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

import java.util.UUID;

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
                context.getSource().sendSuccess(() -> Component.literal("Reactor sandbox " + ElnConfig.nuclearSandbox()
                    + ", cosmetic blast " + ElnConfig.nuclearSandboxBlast()
                    + ", decoration block limit " + ElnConfig.nuclearSandboxBlocks()), false);
                return 1;
            }).then(Commands.argument("at", BlockPosArgument.blockPos()).executes(NuclearSandbox::statusAt));
            var clear = Commands.literal("clearMarker").then(Commands.argument("identity", StringArgumentType.word())
                .executes(NuclearSandbox::clearMarker));
            event.getDispatcher().register(Commands.literal("eln").then(Commands.literal("reactorSandbox")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(status).then(clear)));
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
        if (data == null || !data.clearMarker(identity)) {
            context.getSource().sendFailure(Component.literal("No active marker for that reactor in this level."));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Cleared the reactor's fictional marker."), true);
        return 1;
    }

    /** The board's warning and critical levels also have a local reactor cue in sandbox mode. */
    public static void warn(ServerLevel world, BlockPos pos, boolean critical, boolean entered) {
        double x = pos.getX() + .5, y = pos.getY() + 2.9, z = pos.getZ() + .5;
        world.sendParticles(ParticleTypes.CLOUD, x, y, z, critical ? 14 : 5, .45, .18, .45, .04);
        if (critical) world.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 8, .5, .3, .5, .02);
        if (entered || critical) world.playSound(null, pos, ElnSounds.event("eln:nuclear_control_alarm"),
            SoundSource.BLOCKS, critical ? .95f : .55f, critical ? 1.22f : .8f);
    }

    public static void smoke(ServerLevel world, BlockPos pos) {
        world.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + .5, pos.getY() + 2.9, pos.getZ() + .5,
            6, .45, .25, .45, .02);
    }

    public static int meltdown(ServerLevel world, BlockPos pos, UUID owner) {
        double x = pos.getX() + .5, y = pos.getY() + 2.65, z = pos.getZ() + .5;
        world.sendParticles(ParticleTypes.CLOUD, x, y, z, 60, .9, .5, .9, .14);
        world.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 32, .9, .65, .9, .05);
        world.playSound(null, pos, ElnSounds.event("eln:nuclear_control_alarm"), SoundSource.BLOCKS, 1, .65f);
        if (ElnConfig.nuclearSandboxBlast()) {
            world.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0, 0, 0, 0);
            world.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1, .85f);
        }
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
            if (world.getBlockState(at) == state && world.removeBlock(at, false) && ++removed == limit) break;
        }
        return removed;
    }
}
