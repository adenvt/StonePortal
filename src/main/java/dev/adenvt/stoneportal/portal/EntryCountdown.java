package dev.adenvt.stoneportal.portal;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The one entry countdown a player can have, remembering the gate that armed it. Naming the gate is
 * what keeps a fast run from one gate into another safe: the earlier countdown is replaced instead of
 * hiding behind the player's first gate, and a countdown can only finish while the player still
 * stands in the gate that started it.
 *
 * @param <H> the handle used to cancel a countdown, so this stays free of Bukkit
 */
final class EntryCountdown<H> {

    private record Pending<H>(Portal source, H handle) {}

    private final Map<UUID, Pending<H>> pending = new HashMap<>();

    /**
     * @return true when this gate already armed the countdown, so it must not restart
     */
    boolean armedFor(UUID playerId, Portal source) {
        Pending<H> entry = pending.get(playerId);
        return entry != null && entry.source().equals(source);
    }

    /**
     * @return true when any countdown is armed, so callers can skip the lookup when none is
     */
    boolean hasPending(UUID playerId) {
        return pending.containsKey(playerId);
    }

    /**
     * Arms the countdown for {@code source}, discarding whichever gate armed it before.
     *
     * @return the handle to cancel, or {@code null} when nothing was replaced
     */
    H arm(UUID playerId, Portal source, H handle) {
        Pending<H> replaced = pending.put(playerId, new Pending<>(source, handle));
        return replaced == null ? null : replaced.handle();
    }

    /**
     * Finishes the countdown.
     *
     * @param source the gate the countdown was armed by
     * @return true only when that gate is still the one counting down
     */
    boolean complete(UUID playerId, Portal source) {
        Pending<H> entry = pending.get(playerId);
        if (entry == null || !entry.source().equals(source)) {
            return false;
        }
        pending.remove(playerId);
        return true;
    }

    /**
     * @return the handle of the armed countdown, or {@code null} when none was running
     */
    H take(UUID playerId) {
        Pending<H> entry = pending.remove(playerId);
        return entry == null ? null : entry.handle();
    }
}
