package mods.eln.nuclear.hazard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import mods.eln.nuclear.NuclearReactorBinding;
import mods.eln.nuclear.NuclearReactorController;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Per-level fictional failure receipts and their local markers, saved as one record. */
public final class NuclearHazardData extends SavedData {
    public static final int MAX_MARKERS = 4096;
    static final int MARKER_STRENGTH = 24;

    private record Marker(NuclearFailureReceipt receipt, int radius, boolean active, long expires) {
        static final Codec<Marker> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            NuclearFailureReceipt.CODEC.fieldOf("receipt").forGetter(Marker::receipt),
            Codec.intRange(0, NuclearHazardSource.MAX_RADIUS).fieldOf("radius").forGetter(Marker::radius),
            Codec.BOOL.optionalFieldOf("active", true).forGetter(Marker::active),
            Codec.LONG.optionalFieldOf("expires", Long.MAX_VALUE).forGetter(Marker::expires)
        ).apply(instance, Marker::new));

        int sample(ServerLevel world, BlockPos position, int radiusCap) {
            if (!active || world.getGameTime() >= expires || expires != Long.MAX_VALUE && mods.eln.ElnConfig.nuclearSandboxContamination() == 0) return 0;
            var binding = receipt.binding();
            if (!binding.dimension().equals(world.dimension().identifier())) return 0;
            int strength = new NuclearHazardSource(binding, MARKER_STRENGTH, Math.min(radius, radiusCap)).sample(position);
            return strength != 0 && NuclearReactorController.isLoaded(world, binding.position()) ? strength : 0;
        }
    }

    public static final Codec<NuclearHazardData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.intRange(1, 1).fieldOf("version").forGetter(data -> 1),
        Marker.CODEC.listOf(0, MAX_MARKERS).fieldOf("markers").forGetter(data -> List.copyOf(data.markers.values()))
    ).apply(instance, (version, entries) -> new NuclearHazardData(entries)));

    public static final SavedDataType<NuclearHazardData> TYPE = new SavedDataType<>(
        Identifier.fromNamespaceAndPath("eln", "nuclear_contamination"), () -> new NuclearHazardData(List.of()), CODEC);

    private final Map<UUID, Marker> markers = new LinkedHashMap<>();

    private NuclearHazardData(List<Marker> entries) {
        for (Marker marker : entries) markers.putIfAbsent(marker.receipt().eventId(), marker);
    }

    boolean latch(NuclearReactorBinding binding, long tick, NuclearHazardSettings settings) {
        return latch(binding, tick, settings, Long.MAX_VALUE);
    }

    boolean latch(NuclearReactorBinding binding, long tick, NuclearHazardSettings settings, long expires) {
        prune(tick);
        if (markers.containsKey(binding.identity()) || markers.size() >= MAX_MARKERS) return false;
        var receipt = new NuclearFailureReceipt(binding, tick);
        markers.put(receipt.eventId(), new Marker(receipt, settings.radiusCap(), true, expires));
        setDirty();
        return true;
    }

    public boolean clearMarker(UUID identity) {
        return clearMarker(identity, 0);
    }

    public boolean clearMarker(UUID identity, long tick) {
        var marker = markers.get(identity);
        if (marker == null || !marker.active() || tick >= marker.expires()) return false;
        if (marker.expires() == Long.MAX_VALUE) markers.put(identity, new Marker(marker.receipt(), marker.radius(), false, Long.MAX_VALUE));
        else markers.remove(identity);
        setDirty();
        return true;
    }

    boolean clearTemporaryMarker(UUID identity, long tick) {
        var marker = markers.get(identity);
        return marker != null && marker.expires() != Long.MAX_VALUE && clearMarker(identity, tick);
    }

    void prune(long tick) {
        if (markers.values().removeIf(marker -> tick >= marker.expires())) setDirty();
    }

    public int size() {
        return markers.size();
    }

    public NuclearFailureReceipt receipt(UUID identity) {
        var marker = markers.get(identity);
        return marker == null ? null : marker.receipt();
    }

    public int sample(ServerLevel world, BlockPos position, NuclearHazardSettings settings) {
        int points = 0;
        for (Marker marker : markers.values()) {
            points = Math.min(settings.pointCap(), points + marker.sample(world, position, settings.radiusCap()));
            if (points == settings.pointCap()) break;
        }
        return points;
    }
}
