package dev.adenvt.stoneportal.portal;

import java.util.Optional;
import java.util.function.Predicate;

/**
 * The order every gate crossing follows: partner, access, cost. Kept free of Bukkit so
 * the ordering is unit tested and so the phase 2 providers can be plugged in without
 * touching the listener code.
 */
public final class TravelPipeline {

    public enum Result {
        TRAVEL,
        NO_PARTNER,
        DENIED
    }

    public record Outcome(Result result, Portal destination, String messageKey) {
    }

    private TravelPipeline() {
    }

    public static Outcome evaluate(Portal source,
                                   Optional<Portal> partner,
                                   Predicate<Portal> accessAllowed,
                                   Predicate<Portal> costAccepted) {
        if (partner.isEmpty()) {
            return new Outcome(Result.NO_PARTNER, null, "no-partner");
        }
        Portal destination = partner.get();
        if (!accessAllowed.test(destination)) {
            return new Outcome(Result.DENIED, destination, "no-access");
        }
        if (!costAccepted.test(destination)) {
            return new Outcome(Result.DENIED, destination, "insufficient-funds");
        }
        return new Outcome(Result.TRAVEL, destination, null);
    }
}
