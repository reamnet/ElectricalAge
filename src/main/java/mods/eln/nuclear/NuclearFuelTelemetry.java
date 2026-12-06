package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;

/** Fuel inventory and estimates at the recent measured fraction of rated gameplay output. */
record NuclearFuelTelemetry(int capacity, int fresh, int spent, int spentCapacity, boolean pending,
                            long assemblySeconds, long supplySeconds, long cycles, long lastTick, int lastGrade) {
    static final NuclearFuelTelemetry OFFLINE = read(new CompoundTag());

    double remainingFraction(int work) { return capacity == 0 ? 0 : (double) work / capacity; }

    CompoundTag write() {
        var tag = new CompoundTag();
        tag.putInt("capacity", capacity);
        tag.putInt("fresh", fresh);
        tag.putInt("spent", spent);
        tag.putInt("spent_capacity", spentCapacity);
        tag.putBoolean("pending", pending);
        tag.putLong("assembly_seconds", assemblySeconds);
        tag.putLong("supply_seconds", supplySeconds);
        tag.putLong("cycles", cycles);
        tag.putLong("last_tick", lastTick);
        tag.putInt("last_grade", lastGrade);
        return tag;
    }

    static NuclearFuelTelemetry read(CompoundTag tag) {
        return new NuclearFuelTelemetry(tag.getIntOr("capacity", 0), tag.getIntOr("fresh", 0),
            tag.getIntOr("spent", 0), tag.getIntOr("spent_capacity", 0), tag.getBooleanOr("pending", false),
            tag.getLongOr("assembly_seconds", -1), tag.getLongOr("supply_seconds", -1), tag.getLongOr("cycles", 0),
            tag.getLongOr("last_tick", -1), tag.getIntOr("last_grade", 0));
    }

    static final class Meter {
        // 24 is a common multiple of the three rated work rates (4, 8 and 12).
        private static final int RATED_UNITS = 24;
        private final int[] history = new int[100];
        private int cursor;
        private int samples;
        private int credited;

        void sample(int grade, int work) {
            if (samples == history.length) credited -= history[cursor];
            else samples++;
            history[cursor] = work * unitsPerWork(grade);
            credited += history[cursor];
            cursor = (cursor + 1) % history.length;
        }

        void idle() {
            samples = 0;
            cursor = 0;
            credited = 0;
        }

        long remainingSeconds(int grade, int work, long queuedRatedTicks) {
            if (samples < 20 || credited < RATED_UNITS || grade < NuclearGrade.BASE || work <= 0) return -1;
            long units = (long) work * unitsPerWork(grade) + queuedRatedTicks * RATED_UNITS;
            return Math.ceilDiv(units * samples, credited * 20L);
        }

        private static int unitsPerWork(int grade) { return RATED_UNITS / NuclearReactorWork.ratedWorkPerTick(grade); }
    }
}
