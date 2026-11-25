package dev.adenvt.stoneportal.portal;

import java.util.List;

/**
 * Vanilla links a portal trip to the nearest nether portal block, and a lit stone portal's
 * interior is made of exactly those blocks. This decides what a vanilla trip should do instead:
 * aim at the nearest portal that is not ours, or refuse the trip when the only candidates are
 * ours — vanilla would otherwise link into one of our frames or build a portal next to it.
 */
public final class VanillaPortalLink {

    /**
     * A portal block vanilla could link to, with its distance from the search origin.
     */
    public record Candidate(double distance, boolean ours) {}

    /**
     * @param targetIndex  index of the candidate to aim at, or -1 to leave the destination alone
     * @param searchRadius radius vanilla should search with
     * @param refuse       whether the vanilla trip has to be cancelled instead
     */
    public record Decision(int targetIndex, int searchRadius, boolean refuse) {}

    private VanillaPortalLink() {}

    /**
     * @param byDistance candidates sorted nearest first
     * @param radius     the radius vanilla was going to search with
     */
    public static Decision choose(List<Candidate> byDistance, int radius) {
        for (int index = 0; index < byDistance.size(); index++) {
            if (!byDistance.get(index).ours()) {
                // Re-search from that portal itself, so nothing closer can win again.
                return new Decision(index, 1, false);
            }
        }
        if (byDistance.isEmpty()) {
            return new Decision(-1, radius, false);
        }
        // Every candidate is ours: vanilla would either link the trip into one of our frames or
        // build an obsidian portal next to it. Neither is wanted, so the trip does not start.
        return new Decision(-1, radius, true);
    }
}
