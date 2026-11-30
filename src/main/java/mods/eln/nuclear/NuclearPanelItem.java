package mods.eln.nuclear;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;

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
        if (player == null || !player.isShiftKeyDown()
            || !level.getBlockState(pos).is(NuclearReactorContent.CONTROLLER.get())) return super.useOn(context);

        if (level instanceof ServerLevel server && player instanceof net.minecraft.server.level.ServerPlayer sender) {
            if (server.mayInteract(player, pos)
                && NuclearReactorController.loadedEntity(server, pos) instanceof NuclearReactorController controller
                && controller.authorized(sender) && controller.binding() != null) {
                bind(context.getItemInHand(), controller.binding());
                player.sendOverlayMessage(Component.translatable("eln.nuclear.link.saved"));
            } else {
                player.sendOverlayMessage(Component.translatable("eln.nuclear.link.denied"));
            }
        }
        return InteractionResult.SUCCESS;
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
