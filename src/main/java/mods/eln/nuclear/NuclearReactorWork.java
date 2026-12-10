package mods.eln.nuclear;

import mods.eln.ElnConfig;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.LongTag;

import java.util.Optional;

/** Server-owned game work and lifecycle. The host owns all items and applies the returned heat once. */
public final class NuclearReactorWork {
    public static final int MAX_DAMAGE = 100;
    public static final int MAX_RESIDUAL = 180;
    public static final int JOULES_PER_WORK = 500;
    private static final int FRESH_JOULES_PER_WORK = 2_500;
    public static final int DEFAULT_FUEL_TICKS = 108_000;
    public static final int MAX_FUEL_TICKS = 2_160_000;
    public static final int WORK_PER_GRADE = 4 * DEFAULT_FUEL_TICKS;
    public static final int LEGACY_WORK_PER_GRADE = 2400;
    static final int MAX_CHARGE_WORK = 4 * MAX_FUEL_TICKS * NuclearGrade.MAX;
    public static final int COOLDOWN_STEP = 3;
    static final int SAVE_VERSION = 1;

    private NuclearActiveCharge charge;
    private int residual;
    private int damage;
    private boolean pendingSpent;
    private boolean running;
    private int fractionalWork;
    private int capacity;
    private int carriedResidual;
    private long completedCycles;
    private boolean upgradedCharge;
    private int heatJoules;

    public NuclearReactorState state() {
        if (damage == MAX_DAMAGE) return NuclearReactorState.FAILED;
        if (running) return NuclearReactorState.RUNNING;
        if (residual > 0) return NuclearReactorState.COOLDOWN;
        return damage == 0 ? NuclearReactorState.OFF : NuclearReactorState.DAMAGED;
    }

    public Optional<NuclearActiveCharge> charge() { return Optional.ofNullable(charge); }
    public int remainingWork() { return charge == null ? 0 : charge.remainingWork(); }
    public int residualWork() { return residual; }
    public int damage() { return damage; }
    public boolean pendingSpent() { return pendingSpent; }
    int capacity() { return capacity; }
    long completedCycles() { return completedCycles; }
    int heatJoules() { return heatJoules; }
    boolean upgradedCharge() { return charge != null && upgradedCharge; }
    static int joulesPerWork(boolean industrial) { return industrial ? FRESH_JOULES_PER_WORK : JOULES_PER_WORK; }

    static int ratedWorkPerTick(int grade) { return 4 * grade; }

    static int fuelCapacity(int grade, int durationTicks) {
        return ratedWorkPerTick(grade) * Math.clamp(durationTicks, 1, MAX_FUEL_TICKS);
    }

    public static double minimumWater(int grade) {
        if (grade < NuclearGrade.BASE || grade > NuclearGrade.MAX) {
            throw new IllegalArgumentException("Unknown fuel grade " + grade);
        }
        return 0.10 + 0.05 * grade;
    }

    boolean canStart(int fuelGrade, double water, boolean cooled) {
        return canStart(fuelGrade, water, cooled, false);
    }

    boolean canStart(int fuelGrade, double water, boolean cooled, boolean manualSandbox) {
        int grade = charge == null ? fuelGrade : charge.grade();
        return !running && damage < MAX_DAMAGE && !pendingSpent && residual == 0 && (cooled || manualSandbox)
            && grade >= NuclearGrade.BASE && grade <= NuclearGrade.MAX
            && Double.isFinite(water) && (manualSandbox || water >= minimumWater(grade));
    }

    /** A zero grade indicates no new assembly. The caller shrinks its input only on CONSUME_ASSEMBLY. */
    public Start start(int fuelGrade, double water, boolean cooled) {
        return start(fuelGrade, water, cooled, ElnConfig.reactorFuelDurationTicks());
    }

    Start start(int fuelGrade, double water, boolean cooled, int durationTicks) {
        if (!canStart(fuelGrade, water, cooled)) return Start.REJECTED;
        return activate(fuelGrade, durationTicks);
    }

    boolean canContinue(int fuelGrade, double water, boolean manualSandbox) {
        int grade = charge == null ? fuelGrade : charge.grade();
        return !running && (manualSandbox ? damage < MAX_DAMAGE : damage == 0) && grade >= NuclearGrade.BASE && grade <= NuclearGrade.MAX
            && Double.isFinite(water) && (manualSandbox || water >= minimumWater(grade));
    }

    Start activate(int fuelGrade, int durationTicks) {
        return activate(fuelGrade, durationTicks, true);
    }

    Start activate(int fuelGrade, int durationTicks, boolean industrial) {
        running = true;
        if (charge != null) return Start.RESUMED;
        upgradedCharge = industrial;
        capacity = fuelCapacity(fuelGrade, durationTicks);
        charge = new NuclearActiveCharge(fuelGrade, capacity);
        carriedResidual = residual;
        return Start.CONSUME_ASSEMBLY;
    }

    public enum Start { REJECTED, RESUMED, CONSUME_ASSEMBLY }

    public void stop() {
        running = false;
    }

    /** Credits integer heat work only while fully loaded. No ticks are made up after suspension. */
    public int step(boolean available, double water) {
        return step(available, water, NuclearOperation.FULL);
    }

    int step(boolean available, double water, int outputPercent) {
        return step(available, water, outputPercent, false);
    }

    int step(boolean available, double water, int outputPercent, boolean manualSandbox) {
        heatJoules = 0;
        if (!available) {
            stop();
            return 0;
        }
        int heat;
        int grade = charge == null ? NuclearGrade.BASE : charge.grade();
        boolean dry = !Double.isFinite(water) || !manualSandbox && water < minimumWater(grade);
        if (running) {
            int budget = ratedWorkPerTick(grade) * Math.clamp(outputPercent, 0, NuclearOperation.FULL) + fractionalWork;
            int spent = Math.min(budget / NuclearOperation.FULL, charge.remainingWork());
            fractionalWork = budget % NuclearOperation.FULL;
            int retained = Math.min(Math.min(grade, spent), MAX_RESIDUAL - residual);
            int remaining = charge.remainingWork() - spent;
            heat = spent - retained;
            // The existing cooldown reserve keeps its original joules per unit, including across grade changes.
            heatJoules = spent * joulesPerWork(upgradedCharge) - retained * JOULES_PER_WORK;
            residual += retained;
            if (remaining == 0) {
                charge = null;
                capacity = 0;
                carriedResidual = 0;
                fractionalWork = 0;
                pendingSpent = true;
                if (completedCycles < Long.MAX_VALUE) completedCycles++;
                stop();
            } else if (spent > 0) {
                charge = new NuclearActiveCharge(grade, remaining);
            }
            if (dry) {
                hurt(grade);
                stop();
            }
        } else {
            heat = Math.min(COOLDOWN_STEP, residual);
            heatJoules = heat * JOULES_PER_WORK;
            residual -= heat;
            carriedResidual = Math.min(carriedResidual, residual);
            if (heat > 0 && dry) hurt(grade);
        }
        return heat;
    }

    void failFromInstability() {
        damage = MAX_DAMAGE;
        stop();
    }

    void wearFromInstability(int risk) {
        // A recovered warning leaves its peak wear. Only the meltdown transition can finish the chassis.
        if (risk >= 35) damage = Math.max(damage, Math.min(MAX_DAMAGE - 1, risk - 20));
    }

    boolean repair() {
        if (damage == MAX_DAMAGE || residual != 0 || running) return false;
        damage = 0;
        return true;
    }

    private void hurt(int grade) {
        damage = Math.min(MAX_DAMAGE, damage + grade);
        if (damage == MAX_DAMAGE) stop();
    }

    /** Clear only after the owner commits the pending output to its inventory or drops it during dismantling. */
    public void acknowledgeSpent() { pendingSpent = false; }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("version", SAVE_VERSION);
        tag.putString("state", state().name());
        tag.putInt("damage", damage);
        tag.putInt("residual_work", residual);
        tag.putBoolean("pending_spent", pendingSpent);
        tag.putLong("completed_cycles", completedCycles);
        if (charge != null) {
            CompoundTag active = new CompoundTag();
            charge.write(active);
            tag.put("active_charge", active);
            tag.putInt("charge_capacity", capacity);
            tag.putInt("fractional_work", fractionalWork);
            if (upgradedCharge) tag.putBoolean("upgraded_charge", true);
            if (carriedResidual > 0) tag.putInt("carried_residual", carriedResidual);
        }
        return tag;
    }

    /** Cold defaults for missing state. Malformed or unknown versions latch a disabled recovery state. */
    public static NuclearReactorWork load(CompoundTag tag) {
        if (tag == null) return new NuclearReactorWork();
        var state = NuclearReactorState.parseSavedName(tag.getStringOr("state", ""));
        if (!(tag.get("version") instanceof IntTag version) || version.value() != SAVE_VERSION
            || !(tag.get("damage") instanceof IntTag damage) || damage.value() < 0 || damage.value() > MAX_DAMAGE
            || !(tag.get("residual_work") instanceof IntTag residual) || residual.value() < 0 || residual.value() > MAX_RESIDUAL
            || !(tag.get("pending_spent") instanceof ByteTag pending) || pending.value() < 0 || pending.value() > 1
            || state.isEmpty()) return recovery();

        NuclearReactorWork work = new NuclearReactorWork();
        work.charge = NuclearActiveCharge.read(tag.getCompound("active_charge").orElse(null)).orElse(null);
        if (tag.contains("active_charge") && work.charge == null) return recovery();
        if (tag.contains("completed_cycles")) {
            if (!(tag.get("completed_cycles") instanceof LongTag cycles) || cycles.value() < 0) return recovery();
            work.completedCycles = cycles.value();
        }
        if (work.charge != null) {
            if (tag.contains("upgraded_charge")) {
                if (!(tag.get("upgraded_charge") instanceof ByteTag upgraded) || upgraded.value() != 1) return recovery();
                work.upgradedCharge = true;
            }
            int rate = ratedWorkPerTick(work.charge.grade());
            work.capacity = LEGACY_WORK_PER_GRADE * work.charge.grade();
            if (tag.contains("charge_capacity")) {
                if (!(tag.get("charge_capacity") instanceof IntTag capacity) || capacity.value() < rate
                    || capacity.value() > rate * MAX_FUEL_TICKS || capacity.value() % rate != 0) return recovery();
                work.capacity = capacity.value();
            }
            if (tag.contains("fractional_work")) {
                if (!(tag.get("fractional_work") instanceof IntTag fraction) || fraction.value() < 0
                    || fraction.value() >= NuclearOperation.FULL) return recovery();
                work.fractionalWork = fraction.value();
            }
            if (tag.contains("carried_residual")) {
                if (!(tag.get("carried_residual") instanceof IntTag carry) || carry.value() < 0
                    || carry.value() > residual.value()) return recovery();
                work.carriedResidual = carry.value();
            }
        } else if (tag.contains("charge_capacity") || tag.contains("fractional_work") || tag.contains("carried_residual")
            || tag.contains("upgraded_charge")) return recovery();

        work.damage = damage.value();
        work.residual = residual.value();
        work.pendingSpent = pending.value() == 1;
        if (work.charge != null && (work.pendingSpent
            || work.remainingWork() > work.capacity
            || work.remainingWork() + work.residual - work.carriedResidual > work.capacity)) return recovery();
        if (state.get() == NuclearReactorState.RUNNING) {
            if (work.charge == null || work.damage == MAX_DAMAGE) return recovery();
        } else if (state.get() != work.state()) {
            return recovery();
        }
        return work;
    }

    static NuclearReactorWork recovery() {
        NuclearReactorWork work = new NuclearReactorWork();
        work.damage = MAX_DAMAGE;
        return work;
    }
}
