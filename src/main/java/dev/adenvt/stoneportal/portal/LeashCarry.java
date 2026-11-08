package dev.adenvt.stoneportal.portal;

/**
 * A player who crosses a portal brings the mobs they lead along. Vanilla snaps a lead once the holder is
 * more than 10 blocks away, so the mob has to move in the same tick the player moves and the lead is
 * re-anchored afterwards.
 */
public final class LeashCarry {

    /** Vanilla breaks a lead past 10 blocks; scan wider so nothing is silently left behind. */
    static final double SCAN_RADIUS = 16.0D;

    /** 10 blocks squared: the distance vanilla tolerates before the lead snaps. */
    static final double MAX_DISTANCE_SQUARED = 100.0D;

    private LeashCarry() {
    }

    static boolean shouldCarry(boolean leashed, boolean heldByTraveller, double distanceSquared) {
        return leashed && heldByTraveller && distanceSquared <= MAX_DISTANCE_SQUARED;
    }
}
