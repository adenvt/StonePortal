package dev.adenvt.stoneportal.portal;

import java.util.List;

/**
 * Vanilla links a portal trip to the nearest nether portal block, and a lit stone portal's
 * interior is made of exactly those blocks. This decides what a vanilla trip should do instead:
 * aim at the nearest portal that is not ours, or shrink the search so vanilla builds its own
 * rather than landing a player inside one of our frames.
 */
public final class VanillaPortalLink {

    /**
     * A portal block vanilla could link to, with its distance from the search origin.
     */
    public record Candidate(double distance, boolean ours) {
    }

    /**
     * @param targetIndex  index of the candidate to aim at, or -1 to leave the destination alone
     * @param searchRadius radius vanilla should search with
     */
    public record Decision(int targetIndex, int searchRadius) {
    }

    private VanillaPortalLink() {
    }

    /**
     * @param byDistance candidates sorted nearest first
     * @param radius     the radius vanilla was going to search with
     */
    public static Decision choose(List<Candidate> byDistance, int radius) {
        for (int index = 0; index < byDistance.size(); index++) {
            if (!byDistance.get(index).ours()) {
                // Re-search from that portal itself, so nothing closer can win again.
                return new Decision(index, 1);
            }
        }
        if (byDistance.isEmpty()) {
            return new Decision(-1, radius);
        }
        // Every candidate is ours: pull the radius short of the nearest one so vanilla creates a
        // portal of its own instead of using our frame.
        return new Decision(-1, Math.max(1, (int) Math.ceil(byDistance.get(0).distance()) - 1));
    }
}
