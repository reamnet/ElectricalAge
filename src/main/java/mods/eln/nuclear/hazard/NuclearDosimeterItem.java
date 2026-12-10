package mods.eln.nuclear.hazard;

import mods.eln.ElnConfig;
import mods.eln.nuclear.NuclearReactorController;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

/** Reports passive ambient points from the server on the holder’s action bar. */
public final class NuclearDosimeterItem extends Item {
    /** The native item-use cooldown between two samples, in game ticks. */
    public static final int SAMPLE_COOLDOWN_TICKS = 20;

    public NuclearDosimeterItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var at = context.getClickedPos();
        if (context.getPlayer() instanceof ServerPlayer player && player.isShiftKeyDown()
            && player.level().getBlockEntity(at) instanceof NuclearReactorController reactor
            && reactor.clearSandboxZone(player, at)) {
            player.sendSystemMessage(Component.translatable("eln.nuclear.cleanup.zone_cleared"), true);
            return InteractionResult.SUCCESS_SERVER;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }
        return sample(serverPlayer, serverPlayer.getItemInHand(hand), ElnConfig.nuclearHazards());
    }

    /**
     * One authoritative sample for the passed hand stack, shared by the held
     * item and dedicated fixtures. Gated by the stack's own native cooldown;
     * a fresh sample reports the ambient reading on the action bar and then
     * consumes {@link #SAMPLE_COOLDOWN_TICKS}. Player exposure is untouched.
     */
    public static InteractionResult sample(ServerPlayer player, ItemStack stack, NuclearHazardSettings settings) {
        var decision = decide(player.getCooldowns().isOnCooldown(stack),
            () -> NuclearHazards.reading(player.level(), player.blockPosition(), settings));
        if (decision.blocked()) {
            return InteractionResult.PASS;
        }
        player.getCooldowns().addCooldown(stack, SAMPLE_COOLDOWN_TICKS);
        player.sendSystemMessage(decision.message(), true);
        return decision.result();
    }

    /** The pure use decision for one sample, checked by JUnit without any live player or registry. */
    record Decision(boolean blocked, InteractionResult result, Component message) {
    }

    static Decision decide(boolean onCooldown, Supplier<NuclearDetectorReading> reading) {
        if (onCooldown) {
            return new Decision(true, InteractionResult.PASS, Component.empty());
        }
        return new Decision(false, InteractionResult.SUCCESS, NuclearDosimeterText.reading(reading.get()));
    }
}
