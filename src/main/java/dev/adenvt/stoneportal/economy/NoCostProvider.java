package dev.adenvt.stoneportal.economy;

import dev.adenvt.stoneportal.portal.Portal;
import org.bukkit.entity.Player;

import java.util.Optional;

public final class NoCostProvider implements TravelCostProvider {

    @Override
    public Optional<Cost> costOf(Player player, Portal source, Portal destination) {
        return Optional.empty();
    }

    @Override
    public boolean charge(Player player, Cost cost) {
        return true;
    }
}
