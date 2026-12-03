package mods.eln.nuclear;

import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;

import java.util.Optional;

/** Server-owned game work and lifecycle. The host owns all items and applies the returned heat once. */
public final class NuclearReactorWork {
    public static final int MAX_DAMAGE = 100;
    public static final int MAX_RESIDUAL = 180;
    public static final int JOULES_PER_WORK = 500;
    public static final int WORK_PER_GRADE = 2400;
    public static final int COOLDOWN_STEP = 3;
    static final int SAVE_VERSION = 1;

    private NuclearActiveCharge charge;
    private int residual;
    private int damage;
    private boolean pendingSpent;
    private boolean running;
    private int fractionalWork;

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

    public static double minimumWater(int grade) {
        if (grade < NuclearGrade.BASE || grade > NuclearGrade.MAX) {
            throw new IllegalArgumentException("Unknown fuel grade " + grade);
        }
        return 0.10 + 0.05 * grade;
    }

    boolean canStart(int fuelGrade, double water, boolean cooled) {
        int grade = charge == null ? fuelGrade : charge.grade();
        return !running && damage < MAX_DAMAGE && !pendingSpent && residual == 0 && cooled
            && grade >= NuclearGrade.BASE && grade <= NuclearGrade.MAX
            && Double.isFinite(water) && water >= minimumWater(grade);
    }

    /** A zero grade indicates no new assembly. The caller shrinks its input only on CONSUME_ASSEMBLY. */
    public Start start(int fuelGrade, double water, boolean cooled) {
        if (!canStart(fuelGrade, water, cooled)) return Start.REJECTED;
        running = true;
        if (charge != null) return Start.RESUMED;
        charge = new NuclearActiveCharge(fuelGrade, WORK_PER_GRADE * fuelGrade);
        return Start.CONSUME_ASSEMBLY;
    }

    public enum Start { REJECTED, RESUMED, CONSUME_ASSEMBLY }

    public void stop() {
        running = false;
        fractionalWork = 0;
    }

    /** Credits integer heat work only while fully loaded. No ticks are made up after suspension. */
    public int step(boolean available, double water) {
        return step(available, water, NuclearOperation.FULL);
    }

    int step(boolean available, double water, int outputPercent) {
        if (!available) {
            stop();
            return 0;
        }
        int heat;
        int grade = charge == null ? NuclearGrade.BASE : charge.grade();
        boolean dry = !Double.isFinite(water) || water < minimumWater(grade);
        if (running) {
            int budget = grade * 4 * Math.clamp(outputPercent, 0, NuclearOperation.FULL) + fractionalWork;
            int spent = Math.min(budget / NuclearOperation.FULL, charge.remainingWork());
            fractionalWork = budget % NuclearOperation.FULL;
            int retained = Math.min(Math.min(grade, spent), MAX_RESIDUAL - residual);
            int remaining = charge.remainingWork() - spent;
            heat = spent - retained;
            residual += retained;
            if (remaining == 0) {
                charge = null;
                pendingSpent = true;
                stop();
            } else {
                charge = new NuclearActiveCharge(grade, remaining);
            }
            if (dry) {
                hurt(grade);
                stop();
            }
        } else {
            heat = Math.min(COOLDOWN_STEP, residual);
            residual -= heat;
            if (heat > 0 && dry) hurt(grade);
        }
        return heat;
    }

    void failFromInstability() {
        damage = MAX_DAMAGE;
        stop();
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
        if (charge != null) {
            CompoundTag active = new CompoundTag();
            charge.write(active);
            tag.put("active_charge", active);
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
        if (tag.contains("active_charge") && (work.charge == null
            || work.charge.remainingWork() > WORK_PER_GRADE * work.charge.grade())) return recovery();

        work.damage = damage.value();
        work.residual = residual.value();
        work.pendingSpent = pending.value() == 1;
        if (work.charge != null && (work.pendingSpent
            || work.remainingWork() + work.residual > WORK_PER_GRADE * work.charge.grade())) return recovery();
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
