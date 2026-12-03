package mods.eln.transparentnode.industrial;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import static mods.eln.i18n.I18N.tr;

public final class AutomationCommands {
    private AutomationCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> event.getDispatcher().register(
            Commands.literal("eln").then(Commands.literal("automation")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("grant").then(Commands.argument("console", BlockPosArgument.blockPos())
                    .then(Commands.argument("computer", IntegerArgumentType.integer(0)).executes(c -> change(
                        c.getSource().getPlayerOrException(), BlockPosArgument.getBlockPos(c, "console"),
                        IntegerArgumentType.getInteger(c, "computer"), false, c.getSource())))))
                .then(Commands.literal("revoke").then(Commands.argument("console", BlockPosArgument.blockPos())
                    .executes(c -> change(c.getSource().getPlayerOrException(), BlockPosArgument.getBlockPos(c, "console"),
                        0, true, c.getSource())))))));
    }

    private static int change(ServerPlayer operator, BlockPos pos, int computer, boolean revoke, CommandSourceStack source) {
        if (ScadaLink.INSTANCE.loadedNode(operator.level(), pos) instanceof mods.eln.node.transparent.TransparentNode node
            && node.element instanceof ScadaElement console) {
            boolean accepted = revoke ? console.getAutomation().revoke(operator) : console.getAutomation().grant(operator, computer);
            if (accepted) {
                source.sendSuccess(() -> Component.literal(revoke ? tr("Automation grant revoked.")
                    : tr("Computer %1$ can switch the currently bound circuit.", computer)), false);
                return 1;
            }
        }
        source.sendFailure(Component.literal(tr("Stand near an accessible Grid Control Console with a switchable circuit bound.")));
        return 0;
    }
}
