package mods.eln.nuclear;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Server-published state shared by the client menu and model. */
public record RodFormerDisplay(State state, double progress, double watts) {
    public enum State { OFF, IDLE, WAITING_FOR_POWER, BLOCKED, WORKING, FAULT }

    public static final RodFormerDisplay INITIAL = new RodFormerDisplay(State.OFF, 0, 0);
    private static final State[] STATES = State.values();

    public boolean enabled() {
        return state != State.OFF && state != State.FAULT;
    }

    public void write(DataOutputStream stream) throws IOException {
        stream.writeByte(state.ordinal());
        stream.writeDouble(progress);
        stream.writeDouble(watts);
    }

    public static RodFormerDisplay read(DataInputStream stream) throws IOException {
        int id = stream.readUnsignedByte();
        double progress = stream.readDouble();
        double watts = stream.readDouble();
        if (id >= STATES.length || !Double.isFinite(progress) || progress < 0 || progress > 1
            || !Double.isFinite(watts) || watts < 0) {
            throw new IOException("Invalid rod former display state");
        }
        return new RodFormerDisplay(STATES[id], progress, watts);
    }
}
