package mods.eln.nuclear.hazard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;

import java.util.Optional;

/**
 * A fictional nuclear exposure reading: an invented gameplay score of
 * points a player has accumulated, checked to the 0..1000 domain.
 *
 * <p>Serialization uses the exact NBT integer fields {@code version} and
 * {@code points}. Saved records always carry version 1. Any absent,
 * wrong-typed or out-of-domain data yields an empty {@link Optional} on
 * read; the constructor itself rejects out-of-range points.
 */
public record NuclearExposure(int points) {
    public static final String POINTS = "points";
    public static final String VERSION = "version";
    public static final int MIN_POINTS = 0;
    public static final int MAX_POINTS = 1000;
    public static final int VERSION_1 = 1;

    /**
     * @throws IllegalArgumentException when the points are outside 0..1000
     */
    public NuclearExposure {
        if (points < MIN_POINTS || points > MAX_POINTS) {
            throw new IllegalArgumentException(
                "Nuclear exposure points must be between " + MIN_POINTS + " and "
                    + MAX_POINTS + ": " + points);
        }
    }

    /**
     * Writes a fresh compound carrying the exact integer fields
     * {@code version} = 1 and {@code points}, using standalone
     * {@code putInt} calls.
     */
    public CompoundTag write() {
        CompoundTag tag = new CompoundTag();
        tag.putInt(VERSION, VERSION_1);
        tag.putInt(POINTS, points);
        return tag;
    }

    /**
     * Reads an exposure from the exact integer fields {@code version} and
     * {@code points}. A null compound, a missing field, a wrong NBT type,
     * an unknown version or an out-of-domain point count returns an empty
     * {@link Optional}.
     */
    public static Optional<NuclearExposure> read(CompoundTag tag) {
        if (tag == null) {
            return Optional.empty();
        }
        if (!(tag.get(POINTS) instanceof IntTag)) {
            return Optional.empty();
        }
        if (!(tag.get(VERSION) instanceof IntTag)) {
            return Optional.empty();
        }
        int points = tag.getInt(POINTS).orElseThrow();
        int version = tag.getInt(VERSION).orElseThrow();
        if (version != VERSION_1 || points < MIN_POINTS || points > MAX_POINTS) {
            return Optional.empty();
        }
        return Optional.of(new NuclearExposure(points));
    }
}
