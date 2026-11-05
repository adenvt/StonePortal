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

    record Cost(double amount, String currencyLabel) {
    }
}
