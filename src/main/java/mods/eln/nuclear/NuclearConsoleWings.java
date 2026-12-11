package mods.eln.nuclear;

import mods.eln.nuclear.NuclearEquipmentLinks.Reading;
import mods.eln.nuclear.NuclearEquipmentLinks.Role;
import mods.eln.nuclear.layout.BoardLayout.Control;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Arrays;
import java.util.List;

import static mods.eln.nuclear.NuclearCommandFeedback.*;

/** The shared action and display rules for the Main Console's lower cabinet and dashboard controls. */
final class NuclearConsoleWings {
    static final List<Control> CONTROLS = Arrays.stream(Control.values()).filter(Control::wing).toList();
    private static final List<Role> AUXILIARIES = List.of(Role.PUMP, Role.TURBINE, Role.LOAD);
    private static final int STEP = 5;

    record Indicator(NuclearCommandFeedback status, boolean selected) {
        boolean enabled() { return status == ACCEPTED; }
    }

    private NuclearConsoleWings() { }

    static NuclearCommandFeedback apply(ServerPlayer player, NuclearBoardEntity board, BlockPos access,
                                         NuclearReactorController reactor, Control control) {
        return switch (control) {
            case LOAD_FUEL -> dispatch(player, board, access, NuclearOperatorCommand.LOAD_ASSEMBLY, 0);
            case TAKE_SPENT -> dispatch(player, board, access, NuclearOperatorCommand.TAKE_SPENT, 0);
            case AUTO_REFUEL -> dispatch(player, board, access, NuclearOperatorCommand.TOGGLE_REFUEL, 0);
            case SPENT_EXTRACT -> dispatch(player, board, access, NuclearOperatorCommand.TOGGLE_WASTE, 0);
            case EVENT_ARM, EVENT_PAUSE, EVENT_DOWN, EVENT_UP -> {
                var state = reactor.instruments();
                var availability = eventStatus(control, state);
                yield availability == ACCEPTED
                    ? dispatch(player, board, access, NuclearOperatorCommand.SANDBOX_INTENSITY, eventIntensity(control, state))
                    : availability;
            }
            case WATER_OPEN, WATER_CLOSE, WATER_DOWN, WATER_UP, STEAM_OPEN, STEAM_CLOSE, STEAM_DOWN, STEAM_UP ->
                fluid(player, board, access, reactor, control);
            case PUMP_DOWN, PUMP_UP, TURBINE_DOWN, TURBINE_UP, LOAD_DOWN, LOAD_UP, EQUIPMENT_AUTO, EQUIPMENT_MANUAL ->
                equipment(player, board, reactor, control);
            default -> UNSUPPORTED;
        };
    }

    private static NuclearCommandFeedback dispatch(ServerPlayer player, NuclearBoardEntity board, BlockPos access,
                                                   NuclearOperatorCommand command, int value) {
        return NuclearBoardMenu.apply(player, board, access, command, value);
    }

    private static NuclearCommandFeedback fluid(ServerPlayer player, NuclearBoardEntity board, BlockPos access,
                                                NuclearReactorController reactor, Control control) {
        var role = role(control);
        int channel = role == Role.INLET ? 0 : 1;
        int opening = opening(control);
        if (board.hasFluidModule()) {
            var module = board.fluidModule(player.level());
            if (module == null) return FIELD_UNAVAILABLE;
            int action = opening >= 0 ? channel * NuclearFluidModule.CHANNEL_COMMANDS
                + (opening == 0 ? NuclearFluidModule.CLOSED : NuclearFluidModule.OPEN) : module.stepCommand(channel, step(control));
            return fieldFeedback(dispatch(player, board, access, NuclearOperatorCommand.FLUID_ACTION, action));
        }
        if (!NuclearReactorControls.tryOperatorAction(player, NuclearOperatorCommand.WING_CONTROL)) return RATE_LIMIT;
        var result = opening >= 0 ? board.equipment().command(player, reactor, role, opening, false)
            : board.equipment().nudge(player, reactor, role, step(control));
        if (result == ACCEPTED) board.equipmentChanged();
        return fieldFeedback(result);
    }

    private static NuclearCommandFeedback equipment(ServerPlayer player, NuclearBoardEntity board,
                                                    NuclearReactorController reactor, Control control) {
        if (!NuclearReactorControls.tryOperatorAction(player, NuclearOperatorCommand.WING_CONTROL)) return RATE_LIMIT;
        var links = board.equipment();
        NuclearCommandFeedback result;
        var role = role(control);
        if (role != null) result = links.nudge(player, reactor, role, step(control));
        else {
            boolean automatic = control == Control.EQUIPMENT_AUTO;
            if (automatic && reactor.manualSandbox()) return MANUAL_SANDBOX;
            result = UNAVAILABLE;
            for (var auxiliary : AUXILIARIES) {
                var response = automatic ? links.command(player, reactor, auxiliary, 100, true)
                    : links.manual(player, reactor, auxiliary);
                if (response == ACCEPTED || result == UNAVAILABLE) result = response;
            }
        }
        if (result == ACCEPTED) board.equipmentChanged();
        return fieldFeedback(result);
    }

    static Indicator indicator(Control control, NuclearInstrumentation state, List<Reading> equipment,
                               NuclearFluidModule.Readings fluid, boolean hasModule) {
        if (!state.available()) return new Indicator(UNAVAILABLE, false);
        var role = role(control);
        if (role != null) {
            var reading = equipment.get(role.ordinal());
            if (NuclearEquipmentLinks.valveRole(role)) {
                var valve = fluid.valve(role == Role.INLET ? 0 : 1);
                if (hasModule && !fluid.available()) return new Indicator(FIELD_UNAVAILABLE, false);
                if (hasModule && !fluid.remote()) return new Indicator(FLUID_LOCAL, false);
                int opening = opening(control);
                boolean opened = hasModule ? valve.open() : reading.requested() > 0;
                return new Indicator(equipmentStatus(hasModule ? valve.status() : reading.status(),
                    !hasModule && opening < 0 && reading.switchOnly()), opening >= 0 && opened == (opening > 0));
            }
            return new Indicator(equipmentStatus(reading.status(), reading.switchOnly()), false);
        }
        return switch (control) {
            case LOAD_FUEL -> new Indicator(ACCEPTED, false);
            case TAKE_SPENT -> new Indicator(state.has(NuclearInstrumentation.WASTE_EXTRACTION) && state.fuel().spent() > 0
                ? ACCEPTED : NO_SPENT, false);
            case AUTO_REFUEL, SPENT_EXTRACT -> new Indicator(state.has(NuclearInstrumentation.EMERGENCY) ? EMERGENCY : ACCEPTED,
                state.has(control == Control.AUTO_REFUEL ? NuclearInstrumentation.AUTO_REFUEL : NuclearInstrumentation.WASTE_EXTRACTION));
            case EQUIPMENT_AUTO, EQUIPMENT_MANUAL -> equipmentMode(control, state, equipment);
            case EVENT_ARM, EVENT_PAUSE, EVENT_DOWN, EVENT_UP -> new Indicator(eventStatus(control, state),
                control == Control.EVENT_ARM && state.sandboxIntensity() > 0
                    || control == Control.EVENT_PAUSE && state.sandboxProgress() > 0 && state.sandboxIntensity() == 0);
            default -> new Indicator(UNSUPPORTED, false);
        };
    }

    private static Indicator equipmentMode(Control control, NuclearInstrumentation state, List<Reading> equipment) {
        boolean automatic = control == Control.EQUIPMENT_AUTO;
        if (automatic && state.manualSandbox()) return new Indicator(MANUAL_SANDBOX, false);
        var ready = AUXILIARIES.stream().map(role -> equipment.get(role.ordinal()))
            .filter(reading -> reading.status() == NuclearEquipmentLinks.Status.READY).toList();
        return new Indicator(ready.isEmpty() ? FIELD_UNAVAILABLE : ACCEPTED,
            !ready.isEmpty() && ready.stream().allMatch(reading -> reading.automatic() == automatic));
    }

    private static NuclearCommandFeedback fieldFeedback(NuclearCommandFeedback status) {
        return status == UNAVAILABLE ? FIELD_UNAVAILABLE : status;
    }

    private static NuclearCommandFeedback equipmentStatus(NuclearEquipmentLinks.Status status, boolean switchOnly) {
        return switch (status) {
            case UNLINKED, UNAVAILABLE -> FIELD_UNAVAILABLE;
            case DISCONNECTED -> DISCONNECTED;
            case EXTERNAL -> EXTERNAL;
            case READY -> switchOnly ? UNSUPPORTED : ACCEPTED;
        };
    }

    static Role role(Control control) {
        return switch (control) {
            case WATER_OPEN, WATER_CLOSE, WATER_DOWN, WATER_UP -> Role.INLET;
            case STEAM_OPEN, STEAM_CLOSE, STEAM_DOWN, STEAM_UP -> Role.OUTLET;
            case PUMP_DOWN, PUMP_UP -> Role.PUMP;
            case TURBINE_DOWN, TURBINE_UP -> Role.TURBINE;
            case LOAD_DOWN, LOAD_UP -> Role.LOAD;
            default -> null;
        };
    }

    private static int step(Control control) {
        return switch (control) {
            case WATER_DOWN, STEAM_DOWN, PUMP_DOWN, TURBINE_DOWN, LOAD_DOWN, EVENT_DOWN -> -STEP;
            default -> STEP;
        };
    }

    private static int opening(Control control) {
        return switch (control) {
            case WATER_OPEN, STEAM_OPEN -> 100;
            case WATER_CLOSE, STEAM_CLOSE -> 0;
            default -> -1;
        };
    }

    private static NuclearCommandFeedback eventStatus(Control control, NuclearInstrumentation state) {
        boolean armed = state.sandboxIntensity() > 0;
        if (!state.has(NuclearInstrumentation.SANDBOX_ENABLED) || (state.sandboxEffects() & 4) == 0 || state.failed())
            return SANDBOX_LOCKED;
        if (control == Control.EVENT_ARM) return armed || state.manualSandbox() ? ACCEPTED : MANUAL_SANDBOX;
        if (!armed) return control == Control.EVENT_PAUSE ? ACCEPTED : EVENT_NOT_ARMED;
        return eventIntensity(control, state) == 0 && state.sandboxProgress() >= 85 ? SANDBOX_LOCKED : ACCEPTED;
    }

    private static int eventIntensity(Control control, NuclearInstrumentation state) {
        return switch (control) {
            case EVENT_ARM -> state.sandboxIntensity() == 0 ? 25 : state.sandboxIntensity();
            case EVENT_PAUSE -> 0;
            default -> Math.clamp(state.sandboxIntensity() + step(control), 0, 100);
        };
    }
}
