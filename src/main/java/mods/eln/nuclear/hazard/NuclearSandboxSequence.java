package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;

/** Saved, purely fictional event clock. Only the terminal transition returns an effect receipt. */
public final class NuclearSandboxSequence {
    public enum Stage { NORMAL, WARNING, DAMAGE, CRITICAL, MELTDOWN, TERMINAL }

    private static final int COMPLETE = 1000;
    private static final int MELTDOWN = 850;
    private int progress;
    private int intensity;

    public Stage stage() {
        if (progress >= COMPLETE) return Stage.TERMINAL;
        if (progress >= MELTDOWN) return Stage.MELTDOWN;
        if (progress >= 650) return Stage.CRITICAL;
        if (progress >= 350) return Stage.DAMAGE;
        if (progress > 0) return Stage.WARNING;
        return Stage.NORMAL;
    }

    public int percent() { return progress / 10; }
    public int intensity() { return intensity; }

    public boolean setIntensity(int value) {
        if (value < 0 || value > 100 || progress == COMPLETE || progress >= MELTDOWN && value == 0) return false;
        intensity = value;
        if (value > 0 && progress == 0) progress = 10;
        return true;
    }

    public boolean tick(boolean enabled, boolean meltdownEnabled) {
        if (!enabled || intensity == 0 || progress == COMPLETE) return false;
        int limit = meltdownEnabled ? COMPLETE : MELTDOWN - 1;
        if (progress >= limit) return false;
        progress = Math.min(limit, progress + 1 + intensity / 10);
        if (progress != COMPLETE) return false;
        intensity = 0;
        return true;
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("progress", progress);
        tag.putInt("intensity", intensity);
        return tag;
    }

    public static NuclearSandboxSequence load(CompoundTag tag, boolean terminal) {
        var state = new NuclearSandboxSequence();
        int savedProgress = tag.getIntOr("progress", 0);
        int savedIntensity = tag.getIntOr("intensity", 0);
        if (terminal) state.progress = COMPLETE;
        else if (savedProgress >= 0 && savedProgress < COMPLETE && savedIntensity >= 0 && savedIntensity <= 100
            && (savedProgress < MELTDOWN || savedIntensity > 0)) {
            state.progress = savedProgress;
            state.intensity = savedIntensity;
        }
        return state;
    }
}
