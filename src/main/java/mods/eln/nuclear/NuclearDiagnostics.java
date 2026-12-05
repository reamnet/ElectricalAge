package mods.eln.nuclear;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A server snapshot of the conditions behind the board's protection and supply displays. */
record NuclearDiagnostics(int resetBlocks, int residualTicks, int holdTicks, int minimumWater, boolean inletConnected,
                          boolean outletConnected, NuclearOperation.AutoLimit autoLimit, List<AlarmEvent> history) {
    static final NuclearDiagnostics OFFLINE = new NuclearDiagnostics(0, 0, 0, 0, false, false,
        NuclearOperation.AutoLimit.NONE, List.of());
    static final int HISTORY_LIMIT = 8;
    private static final int ALARM_MASK = (1 << NuclearOperation.Alarm.values().length) - 1;

    enum ResetBlock {
        NO_FAULT, PERMANENT_DAMAGE, RUNNING, RESIDUAL, HOT, LOW_WATER, UNSTABLE, RODS, HOLD;

        int bit() { return 1 << ordinal(); }

        Component text() {
            return Component.translatable("eln.nuclear.board.reset." + name().toLowerCase(Locale.ROOT));
        }
    }

    record AlarmEvent(long tick, int raised, int cleared) { }

    CompoundTag write() {
        var tag = new CompoundTag();
        tag.putInt("reset_blocks", resetBlocks);
        tag.putInt("residual_ticks", residualTicks);
        tag.putInt("hold_ticks", holdTicks);
        tag.putInt("minimum_water", minimumWater);
        tag.putBoolean("inlet_connected", inletConnected);
        tag.putBoolean("outlet_connected", outletConnected);
        tag.putInt("automatic_limit", autoLimit.ordinal());
        writeHistory(tag, history);
        return tag;
    }

    static NuclearDiagnostics read(CompoundTag tag) {
        var limits = NuclearOperation.AutoLimit.values();
        int limit = Math.clamp(tag.getIntOr("automatic_limit", 0), 0, limits.length - 1);
        return new NuclearDiagnostics(tag.getIntOr("reset_blocks", 0), tag.getIntOr("residual_ticks", 0),
            tag.getIntOr("hold_ticks", 0), tag.getIntOr("minimum_water", 0),
            tag.getBooleanOr("inlet_connected", false), tag.getBooleanOr("outlet_connected", false), limits[limit], readHistory(tag));
    }

    static void writeHistory(CompoundTag tag, List<AlarmEvent> history) {
        var list = new ListTag();
        for (var event : history) {
            var row = new CompoundTag();
            row.putLong("tick", event.tick());
            row.putInt("raised", event.raised());
            row.putInt("cleared", event.cleared());
            list.add(row);
        }
        if (!list.isEmpty()) tag.put("alarm_history", list);
    }

    static List<AlarmEvent> readHistory(CompoundTag tag) {
        var history = new ArrayList<AlarmEvent>(HISTORY_LIMIT);
        var list = tag.getListOrEmpty("alarm_history");
        for (int i = 0; i < Math.min(HISTORY_LIMIT, list.size()); i++) {
            var row = list.getCompoundOrEmpty(i);
            long tick = row.getLongOr("tick", -1);
            int raised = row.getIntOr("raised", 0) & ALARM_MASK;
            int cleared = row.getIntOr("cleared", 0) & ALARM_MASK;
            if (tick >= 0 && (raised | cleared) != 0 && (raised & cleared) == 0)
                history.add(new AlarmEvent(tick, raised, cleared));
        }
        return List.copyOf(history);
    }
}
