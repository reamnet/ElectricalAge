package mods.eln.nuclear;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;

/** Read-only SCADA access through the same loaded identity, range and operator checks as nuclear instruments. */
public final class NuclearScadaTelemetry {
    private NuclearScadaTelemetry() {}

    public record Reading(String state, int workPercent, int temperature, int pressure, int alarms, boolean emergency,
                          double fuelPercent, int fresh, int spent, int spentCapacity, boolean spentBlocked,
                          boolean pendingSpent, long assemblySeconds, long supplySeconds, int centiWorkPerTick, long cycles,
                          boolean autoRefuel, boolean operatingPermission, List<String> activeAlarms, String shutdownReason,
                          int grade, int ratedThermal, int requestedThermal, int actualThermal, int electrical, int net,
                          boolean netAvailable, boolean waterConnected, boolean steamConnected, List<String> limits,
                          boolean sandboxEnabled, String sandboxStage, int sandboxProgress, int sandboxIntensity) {}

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

    public record FluidReading(String mode, int inletPosition, int outletPosition, int inletGramsPerSecond,
                               int outletGramsPerSecond, boolean inletAvailable, boolean outletAvailable,
                               boolean inletConnected, boolean outletConnected, boolean alarm) { }

    public static FluidReading readFluidModule(ServerPlayer player, BlockPos access, NuclearReactorBinding binding) {
        var world = player.level();
        var module = NuclearFluidModule.resolve(world, access, binding);
        if (module == null || !module.authorized(player) || !world.mayInteract(player, access)) return null;
        var data = module.sample(world, null);
        var inlet = data.inlet();
        var outlet = data.outlet();
        return new FluidReading(data.remote() ? "Remote" : "Local", inlet.actual(), outlet.actual(),
            inlet.gramsPerSecond(), outlet.gramsPerSecond(), inlet.available(), outlet.available(),
            inlet.connected(), outlet.connected(), !inlet.adjustable() || !outlet.adjustable()
            || inlet.requested() != inlet.actual() || outlet.requested() != outlet.actual());
    }

    public static Reading read(ServerPlayer player, BlockPos access, NuclearReactorBinding binding) {
        var world = player.level();
        var controller = NuclearReactorControls.linked(world, access, binding);
        if (controller == null || !controller.authorized(player) || !world.mayInteract(player, binding.position())) return null;
        var view = controller.instruments();
        if (!view.available()) return null;
        var fuel = view.fuel();
        var generation = view.generation();
        var limits = Arrays.stream(NuclearGeneration.Limit.values()).filter(limit -> (generation.limits() & limit.bit()) != 0)
            .map(Enum::name).toList();
        var alarms = Arrays.stream(NuclearOperation.Alarm.values())
            .filter(alarm -> (view.alarms() & NuclearOperation.bit(alarm)) != 0).map(Enum::name).toList();
        return new Reading(view.mode().name(), view.output(), view.temperature(), view.pressure(),
            view.alarms(), view.has(NuclearInstrumentation.EMERGENCY), 100 * fuel.remainingFraction(view.charge()),
            fuel.fresh(), fuel.spent(), fuel.spentCapacity(), !view.has(NuclearInstrumentation.WASTE_ROOM),
            fuel.pending(), fuel.assemblySeconds(), fuel.supplySeconds(), view.work(), fuel.cycles(),
            view.has(NuclearInstrumentation.AUTO_REFUEL), view.has(NuclearInstrumentation.OPERATING_PERMISSION),
            alarms, view.trip().name(), view.grade(), generation.ratedThermal(), generation.requestedThermal(),
            generation.actualThermal(), generation.electric(), generation.net(), generation.netAvailable(),
            view.diagnostics().inletConnected(), view.diagnostics().outletConnected(), limits,
            view.has(NuclearInstrumentation.SANDBOX_ENABLED), view.sandboxStage().name(), view.sandboxProgress(), view.sandboxIntensity());
    }
}
