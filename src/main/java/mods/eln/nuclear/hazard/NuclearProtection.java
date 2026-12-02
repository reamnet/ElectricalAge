package mods.eln.nuclear.hazard;

/**
 * Bounded protection for a single exposure sample.
 *
 * <p>A protective equipment rating removes up to its value in fictional points from the
 * current incoming sample. The result is never negative, so protection can never increase
 * exposure. Armor lookup, stacking, maintenance and damage belong to the later server
 * adapter, not this value class.
 */
public record NuclearProtection(int rating) {
    public static final int MIN_RATING = 0;
    public static final int MAX_RATING = 1000;

    public NuclearProtection {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new IllegalArgumentException(
                "Nuclear protection rating must be between " + MIN_RATING + " and " + MAX_RATING + ": " + rating);
        }
    }

    /**
     * Applies this rating to one incoming sample of 0 to 1,000 points.
     *
     * @return the protected sample, floored at zero
     * @throws IllegalArgumentException if the incoming sample is outside 0 to 1,000
     */
    public int apply(int incoming) {
        if (incoming < MIN_RATING || incoming > MAX_RATING) {
            throw new IllegalArgumentException(
                "Incoming exposure points must be between " + MIN_RATING + " and " + MAX_RATING + ": " + incoming);
        }
        return Math.max(MIN_RATING, incoming - rating);
    }
}
