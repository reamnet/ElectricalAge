package mods.eln.transparentnode.energyconverter;

/** Demand and reserve controller from the donor exporter, adapted from Kotlin under LGPL v3.0. */
final class FeExportControl {
    static final double FOLLOW_TIME = 0.5;

    private FeExportControl() {}

    static double demand(double previous, double taken, double dt) {
        return previous + (taken - previous) * Math.min(1, dt / FOLLOW_TIME);
    }

    static double bufferTarget(double demand, double limit) {
        return Math.min(Math.max(demand, 500) * FOLLOW_TIME, limit);
    }

    static double power(double demand, double buffer, double limit) {
        if (limit <= 0) return 0;
        double refill = Math.max(0, bufferTarget(demand, limit) - buffer) / FOLLOW_TIME;
        return Math.clamp(demand + refill, 0, limit);
    }
}
