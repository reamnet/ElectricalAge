package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

/** Read-only SCADA access through the same loaded identity, range and operator checks as nuclear instruments. */
public final class NuclearScadaTelemetry {
    private NuclearScadaTelemetry() {}

    public record Reading(String state, int workPercent, int temperature, int pressure, int alarms, boolean emergency) {}

    public static NuclearReactorBinding capture(ServerPlayer player, BlockPos touched) {
        var world = player.level();
        if (!world.mayInteract(player, touched)) return null;
        var entity = NuclearReactorController.loadedEntity(world, touched);
        var binding = switch (entity) {
            case NuclearReactorController controller -> controller.binding();
            case NuclearReactorFragment fragment -> fragment.binding();
            case null, default -> null;
        };
        var controller = NuclearReactorController.resolve(world, binding);
        return controller != null && controller.claims(touched) && controller.authorized(player)
            && world.mayInteract(player, binding.position()) ? binding : null;
    }

    public static Reading read(ServerPlayer player, BlockPos access, NuclearReactorBinding binding) {
        var world = player.level();
        var controller = NuclearReactorControls.linked(world, access, binding);
        if (controller == null || !controller.authorized(player) || !world.mayInteract(player, binding.position())) return null;
        var view = controller.instruments();
        return view.available() ? new Reading(view.mode().name(), view.output(), view.temperature(), view.pressure(),
            view.alarms(), view.has(NuclearInstrumentation.EMERGENCY)) : null;
    }
}
