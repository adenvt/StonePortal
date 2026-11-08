package dev.adenvt.stoneportal.economy;

import dev.adenvt.stoneportal.portal.Portal;
import org.bukkit.entity.Player;

import java.util.Optional;

/**
 * Phase 2 seam: a Vault backed implementation implements the same contract, the plugin
 * only has to resolve it in {@code onEnable}.
 */
public interface TravelCostProvider {

    Optional<Cost> costOf(Player player, Portal source, Portal destination);

    /**
     * @return {@code false} when the player cannot pay, the travel is then aborted
     */
    boolean charge(Player player, Cost cost);

    default void reload() {
    }

    /**
     * A fare for one traveller. {@link #times(int)} scales it for a whole travel unit, because a player pays
     * for every mob they bring through the gate.
     */
    record Cost(double amount, String currencyLabel) {

        /**
         * @param travellers player plus the living mobs he moves with; values below 1 mean "the player
         *                   alone", so a fare is never waived by a bad count
         */
        public Cost times(int travellers) {
            return new Cost(amount * Math.max(1, travellers), currencyLabel);
        }
    }
}
