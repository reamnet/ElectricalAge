package mods.eln.nuclear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;

import java.util.function.Consumer;

/** Sneak-use at the owning controller copies its address into the panel before placement. */
public final class NuclearPanelItem extends BlockItem {
    private static final String TARGET = "reactor_target";

    NuclearPanelItem(NuclearPanelBlock block, Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        var player = context.getPlayer();
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (player == null || !player.isShiftKeyDown()) return super.useOn(context);
        var state = level.getBlockState(pos);
        if (state.is(getBlock())) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sender
                && NuclearReactorController.loadedEntity(sender.level(), pos) instanceof NuclearPanelEntity panel) {
                var binding = target(context.getItemInHand());
                var reactor = NuclearReactorControls.linked(sender.level(), pos, binding);
                if (!panel.canManage(sender)) sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.manage_denied"));
                else if (binding == null) sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.bind_first"));
                else if (reactor == null) sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.target_inaccessible"));
                else if (!reactor.authorized(sender)) sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.denied"));
                else {
                    panel.bind(binding);
                    sender.sendOverlayMessage(Component.translatable("eln.nuclear.link.relinked", address(binding)));
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!state.is(NuclearReactorContent.CONTROLLER.get())) return super.useOn(context);

        if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer sender) {
            if (server.mayInteract(player, pos)
                && NuclearReactorController.loadedEntity(server, pos) instanceof NuclearReactorController controller
                && controller.authorized(sender) && controller.binding() != null) {
                bind(context.getItemInHand(), controller.binding());
                player.sendOverlayMessage(Component.translatable("eln.nuclear.link.saved", address(controller.binding())));
            } else {
                player.sendOverlayMessage(Component.translatable("eln.nuclear.link.denied"));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || target(stack) == null
            || player.pick(player.blockInteractionRange(), 0.0f, false).getType() != HitResult.Type.MISS) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.remove(TARGET));
            player.sendOverlayMessage(Component.translatable("eln.nuclear.link.cleared"));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> output, TooltipFlag flag) {
        var binding = target(stack);
        output.accept(binding == null ? Component.translatable("eln.nuclear.link.unlinked")
            : Component.translatable("eln.nuclear.link.item_target", address(binding)));
        output.accept(Component.translatable("eln.nuclear.link.item_bind_tip"));
        output.accept(Component.translatable("eln.nuclear.link.item_relink_tip"));
        output.accept(Component.translatable("eln.nuclear.link.item_clear_tip"));
    }

    static Component address(NuclearReactorBinding target) {
        var pos = target.position();
        return Component.translatable("eln.nuclear.link.address", pos.getX(), pos.getY(), pos.getZ(), target.dimension().toString());
    }

    static void bind(ItemStack stack, NuclearReactorBinding target) {
        var encoded = NuclearReactorBinding.CODEC.encodeStart(NbtOps.INSTANCE, target).getOrThrow();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(TARGET, encoded));
    }

    static NuclearReactorBinding target(ItemStack stack) {
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().get(TARGET);
        return data == null ? null : NuclearReactorBinding.CODEC.parse(NbtOps.INSTANCE, data).result().orElse(null);
    }
}
