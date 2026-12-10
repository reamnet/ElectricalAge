package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;

/** Server-owned operator settings. All output and risk values are fictional game percentages. */
final class NuclearOperation {
    static final int BANKS = 4;
    static final int FULL = 100;
    static final int WARNING_RISK = 35;
    static final int CRITICAL_RISK = 70;
    private static final int STEP = 5;
    private static final int STEAM_LIMIT_BAR = 14;
    private static final int INSERTED = FULL | FULL << 7 | FULL << 14 | FULL << 21;
    private static final int SHUTDOWN_TICKS = 12;

    enum Mode { OFF, STANDBY, MANUAL, AUTOMATIC, NORMAL_SHUTDOWN, EMERGENCY_SHUTDOWN, COOLDOWN, FAULTED,
        WAITING_FOR_FUEL, WAITING_FOR_OUTPUT, WAITING_FOR_WATER }
    enum Trip { NONE, EMERGENCY_BUTTON, COOLANT, SPENT_OUTPUT, CHARGE_COMPLETE, INSTABILITY,
        OPERATOR_STOP, STRUCTURE_UNAVAILABLE, STRUCTURE_DAMAGED, WORLD_RELOADED, MELTDOWN,
        FUEL_UNAVAILABLE, COOLANT_UNAVAILABLE }
    enum Alarm { LOW_WATER, NO_FUEL, SPENT_BLOCKED, WARNING, CRITICAL, EMERGENCY, FAULT }
    enum AutoLimit { NONE, WATER, STEAM, BOTH }

    private final int[] positions = new int[BANKS];
    private final int[] targets = new int[BANKS];
    private Mode selected = Mode.AUTOMATIC;
    private boolean advancedAutomatic;
    private int demand = FULL;
    private AutoLimit automaticLimit = AutoLimit.NONE;
    private int supplyLimit = FULL;
    private int limit = FULL;
    private int auxiliary;
    private boolean auxiliaryArmed;
    private int risk;
    private boolean emergency;
    private boolean fuelLoading = true;
    private boolean wasteExtraction = true;
    private boolean automaticRefuel = true;
    private boolean manualRefuel;
    private long lastRefuelTick = -1;
    private int lastRefuelGrade;
    private Trip trip = Trip.NONE;
    private long stoppingUntil;
    private long resetAfter;
    private int acknowledged;
    private int previousAlarms;
    private final List<NuclearDiagnostics.AlarmEvent> history = new ArrayList<>(NuclearDiagnostics.HISTORY_LIMIT);
    private long generatedWork;

    NuclearOperation() {
        insertAll();
        Arrays.fill(positions, FULL);
    }

    boolean select(Mode requested) {
        return select(requested, false);
    }

    boolean select(Mode requested, boolean sandboxEnabled) {
        if (!allowsModeChange(requested, emergency, trip, sandboxEnabled)) return false;
        selected = requested;
        if (requested == Mode.AUTOMATIC) {
            advancedAutomatic = true;
            auxiliaryArmed = false;
        }
        return true;
    }

    static boolean allowsModeChange(Mode requested, boolean emergency, Trip trip, boolean sandboxEnabled) {
        if (requested != Mode.MANUAL && requested != Mode.AUTOMATIC) return false;
        // A protected coolant trip can be recovered in sandbox after the operator explicitly resets the latch.
        return !emergency || sandboxEnabled && requested == Mode.MANUAL && (trip == Trip.COOLANT || trip == Trip.INSTABILITY);
    }

    void stop(long now) {
        insertAll();
        auxiliaryArmed = false;
        stoppingUntil = now + SHUTDOWN_TICKS;
    }

    void suspend() {
        stoppingUntil = 0;
        auxiliaryArmed = false;
    }

    void emergency(Trip cause, long tick) {
        if (!emergency) {
            trip = cause;
            resetAfter = tick + 20;
        }
        emergency = true;
        insertAll();
        suspend();
    }

    void terminalFailure(long tick) {
        trip = Trip.MELTDOWN;
        emergency(trip, tick);
    }

    boolean reset(boolean eligible) {
        if (!emergency || !eligible) return false;
        emergency = false;
        risk = 0;
        return true;
    }

    void tick(boolean running, boolean hazardsEnabled, boolean manualSandbox, double waterHeadroom, double steamBar) {
        tick(running, hazardsEnabled, manualSandbox, waterHeadroom, steamBar, FULL);
    }

    void tick(boolean running, boolean hazardsEnabled, boolean manualSandbox, double waterHeadroom, double steamBar,
              int heatTransferLimit) {
        automaticLimit = AutoLimit.NONE;
        supplyLimit = FULL;
        if (running && (advancedAutomatic || selected == Mode.MANUAL) && !manualSandbox) {
            int waterLimit = selected == Mode.MANUAL ? FULL : (int) Math.clamp(25 + waterHeadroom * 500, 25, FULL);
            int steamLimit = (int) Math.clamp((STEAM_LIMIT_BAR - steamBar) * 25, 0, FULL);
            supplyLimit = Math.min(waterLimit, steamLimit);
            if (supplyLimit < Math.min(requestedPercent(), limit)) {
                automaticLimit = waterLimit == steamLimit ? AutoLimit.BOTH : waterLimit < steamLimit ? AutoLimit.WATER : AutoLimit.STEAM;
            }
            supplyLimit = Math.min(supplyLimit, heatTransferLimit);
        }
        if (running && selected == Mode.AUTOMATIC) {
            int output = Math.min(Math.min(demand, limit), supplyLimit);
            Arrays.fill(targets, FULL - output);
        }
        int smallest = FULL;
        int largest = 0;
        for (int bank = 0; bank < BANKS; bank++) {
            positions[bank] += Math.clamp(targets[bank] - positions[bank], -STEP, STEP);
            smallest = Math.min(smallest, positions[bank]);
            largest = Math.max(largest, positions[bank]);
        }
        int output = outputPercent();
        boolean uneven = largest - smallest >= 65 && output >= WARNING_RISK;
        boolean unstable = hazardsEnabled && !manualSandbox && running && selected == Mode.MANUAL && uneven;
        risk = Math.clamp(risk + (unstable ? 1 : -2), 0, FULL);
    }

    int outputPercent() {
        return emergency ? 0 : Math.min(Math.min(withdrawal(positions), requestedPercent()), Math.min(limit, supplyLimit));
    }

    int requestedPercent() { return selected == Mode.MANUAL ? withdrawal(targets) : demand; }

    private static int withdrawal(int[] banks) {
        return (BANKS * FULL - Arrays.stream(banks).sum()) / BANKS;
    }

    boolean target(int bank, int value) {
        if (!manual() || !validBank(bank) || !percent(value)) return false;
        if (bank == BANKS) Arrays.fill(targets, value);
        else targets[bank] = value;
        return true;
    }

    boolean nudge(int bank, int amount) {
        if (!manual() || !validBank(bank) || Math.abs((long) amount) > FULL) return false;
        for (int index = 0; index < BANKS; index++) {
            if (bank == BANKS || bank == index) targets[index] = Math.clamp(targets[index] + amount, 0, FULL);
        }
        return true;
    }

    boolean hold() {
        if (!manual()) return false;
        System.arraycopy(positions, 0, targets, 0, BANKS);
        return true;
    }

    private boolean manual() { return selected == Mode.MANUAL && !emergency; }
    private static boolean validBank(int bank) { return bank >= 0 && bank <= BANKS; }
    static boolean percent(int value) { return value >= 0 && value <= FULL; }
    private void insertAll() { Arrays.fill(targets, FULL); }

    boolean demand(int value) {
        if (selected != Mode.AUTOMATIC || emergency || !percent(value)) return false;
        demand = value;
        return true;
    }

    boolean limit(int value) {
        if (emergency || !percent(value)) return false;
        limit = value;
        return true;
    }

    boolean auxiliary(int value) {
        if (!manual() || !percent(value)) return false;
        auxiliary = value;
        auxiliaryArmed = true;
        return true;
    }

    int auxiliary() { return auxiliary; }
    int auxiliarySignal() { return auxiliaryArmed && manual() ? (auxiliary * 15 + 50) / 100 : 0; }

    boolean toggleFuel() {
        if (emergency) return false;
        fuelLoading = !fuelLoading;
        return true;
    }

    boolean toggleWaste() {
        if (emergency) return false;
        wasteExtraction = !wasteExtraction;
        return true;
    }

    boolean toggleRefuel() {
        if (emergency) return false;
        if (selected == Mode.AUTOMATIC) automaticRefuel = !automaticRefuel;
        else manualRefuel = !manualRefuel;
        return true;
    }

    boolean autoRefuel() { return selected == Mode.AUTOMATIC ? automaticRefuel : manualRefuel; }
    long lastRefuelTick() { return lastRefuelTick; }
    int lastRefuelGrade() { return lastRefuelGrade; }

    void refueled(long tick, int grade) {
        lastRefuelTick = tick;
        lastRefuelGrade = grade;
    }

    void paused(Trip reason) {
        if (!emergency) trip = reason;
    }

    void ended(Trip reason) {
        if (!emergency) trip = reason;
        auxiliaryArmed = false;
        insertAll();
    }

    void recordWork(int spent) {
        generatedWork += Math.min(spent, Long.MAX_VALUE - generatedWork);
    }

    int alarms(boolean water, boolean fuel, boolean waste, boolean fault) {
        return alarms(water, fuel, waste, fault, 0);
    }

    int alarms(boolean water, boolean fuel, boolean waste, boolean fault, int fictionalProgress) {
        int bits = (!water ? bit(Alarm.LOW_WATER) : 0) | (!fuel ? bit(Alarm.NO_FUEL) : 0)
            | (!waste ? bit(Alarm.SPENT_BLOCKED) : 0) | (emergency ? bit(Alarm.EMERGENCY) : 0)
            | (fault ? bit(Alarm.FAULT) : 0);
        if (risk >= WARNING_RISK || fictionalProgress > 0) bits |= bit(Alarm.WARNING);
        if (risk >= CRITICAL_RISK || fictionalProgress >= 65) bits |= bit(Alarm.CRITICAL);
        acknowledged &= bits;
        return bits;
    }

    static int bit(Alarm alarm) { return 1 << alarm.ordinal(); }
    void acknowledge(int alarms) { acknowledged = alarms; }

    void recordAlarms(long tick, int alarms) {
        if (previousAlarms == alarms) return;
        if (history.size() == NuclearDiagnostics.HISTORY_LIMIT) history.removeLast();
        history.addFirst(new NuclearDiagnostics.AlarmEvent(tick, alarms & ~previousAlarms, previousAlarms & ~alarms));
        previousAlarms = alarms;
    }

    List<NuclearDiagnostics.AlarmEvent> history() { return List.copyOf(history); }

    Mode mode(NuclearReactorState state, boolean ready, long now) {
        if (state == NuclearReactorState.FAILED) return Mode.FAULTED;
        if (emergency) return Mode.EMERGENCY_SHUTDOWN;
        if (state == NuclearReactorState.RUNNING) return selected;
        if (now < stoppingUntil) return Mode.NORMAL_SHUTDOWN;
        if (state == NuclearReactorState.COOLDOWN) return Mode.COOLDOWN;
        if (state == NuclearReactorState.DAMAGED) return Mode.FAULTED;
        return ready ? Mode.STANDBY : Mode.OFF;
    }

    boolean advanced() { return advancedAutomatic || selected == Mode.MANUAL; }
    boolean emergency() { return emergency; }
    boolean rodsInserted() { return positions() == INSERTED; }
    int holdTicks(long tick) { return (int) Math.clamp(resetAfter - tick, 0, 20); }
    boolean fuelLoading() { return fuelLoading; }
    boolean wasteExtraction() { return wasteExtraction; }
    int risk() { return risk; }
    int demand() { return demand; }
    int limit() { return limit; }
    AutoLimit automaticLimit() { return automaticLimit; }
    Mode selected() { return selected; }
    Trip trip() { return trip; }
    int acknowledged() { return acknowledged; }
    long generatedWork() { return generatedWork; }
    int positions() { return pack(positions); }
    int targets() { return pack(targets); }
    static int bank(int packed, int bank) { return (packed >>> (7 * bank)) & 127; }

    private static int pack(int[] values) {
        int packed = 0;
        for (int bank = 0; bank < BANKS; bank++) packed |= values[bank] << (7 * bank);
        return packed;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("positions", positions());
        tag.putInt("targets", targets());
        tag.putInt("demand", demand);
        tag.putInt("limit", limit);
        tag.putInt("auxiliary", auxiliary);
        tag.putInt("risk", risk);
        tag.putBoolean("manual", selected == Mode.MANUAL);
        tag.putBoolean("advanced_automatic", advancedAutomatic);
        tag.putBoolean("emergency", emergency);
        tag.putBoolean("fuel_loading", fuelLoading);
        tag.putBoolean("waste_extraction", wasteExtraction);
        tag.putBoolean("automatic_refuel", automaticRefuel);
        tag.putBoolean("manual_refuel", manualRefuel);
        if (lastRefuelGrade > 0) {
            tag.putLong("last_refuel_tick", lastRefuelTick);
            tag.putInt("last_refuel_grade", lastRefuelGrade);
        }
        tag.putString("trip", trip.name());
        tag.putLong("reset_after", resetAfter);
        tag.putInt("acknowledged", acknowledged);
        tag.putInt("previous_alarms", previousAlarms);
        NuclearDiagnostics.writeHistory(tag, history);
        tag.putLong("generated_work", generatedWork);
        return tag;
    }

    static NuclearOperation load(CompoundTag tag) {
        NuclearOperation state = new NuclearOperation();
        if (tag == null) return state;
        int positions = tag.getIntOr("positions", state.positions());
        int targets = tag.getIntOr("targets", state.targets());
        for (int bank = 0; bank < BANKS; bank++) {
            state.positions[bank] = Math.min(FULL, bank(positions, bank));
            state.targets[bank] = Math.min(FULL, bank(targets, bank));
        }
        state.demand = Math.clamp(tag.getIntOr("demand", FULL), 0, FULL);
        state.limit = Math.clamp(tag.getIntOr("limit", FULL), 0, FULL);
        state.auxiliary = Math.clamp(tag.getIntOr("auxiliary", 0), 0, FULL);
        state.risk = Math.clamp(tag.getIntOr("risk", 0), 0, FULL);
        state.selected = tag.getBooleanOr("manual", false) ? Mode.MANUAL : Mode.AUTOMATIC;
        state.advancedAutomatic = tag.getBooleanOr("advanced_automatic", false);
        state.emergency = tag.getBooleanOr("emergency", false);
        if (state.emergency) state.insertAll();
        state.fuelLoading = tag.getBooleanOr("fuel_loading", true);
        state.wasteExtraction = tag.getBooleanOr("waste_extraction", true);
        state.automaticRefuel = tag.getBooleanOr("automatic_refuel", true);
        state.manualRefuel = tag.getBooleanOr("manual_refuel", false);
        int grade = tag.getIntOr("last_refuel_grade", 0);
        long refuelTick = tag.getLongOr("last_refuel_tick", -1);
        if (grade >= NuclearGrade.BASE && grade <= NuclearGrade.MAX && refuelTick >= 0) state.refueled(refuelTick, grade);
        state.generatedWork = Math.max(0, tag.getLongOr("generated_work", 0));
        state.resetAfter = Math.max(0, tag.getLongOr("reset_after", 0));
        int alarmMask = (1 << Alarm.values().length) - 1;
        state.acknowledged = tag.getIntOr("acknowledged", 0) & alarmMask;
        state.previousAlarms = tag.getIntOr("previous_alarms", 0) & alarmMask;
        state.history.addAll(NuclearDiagnostics.readHistory(tag));
        String trip = tag.getStringOr("trip", "");
        for (Trip cause : Trip.values()) if (cause.name().equals(trip)) state.trip = cause;
        return state;
    }
}
