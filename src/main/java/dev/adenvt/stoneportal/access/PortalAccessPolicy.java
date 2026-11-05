package dev.adenvt.stoneportal.access;

import dev.adenvt.stoneportal.portal.Portal;
import org.bukkit.entity.Player;

/**
 * Phase 2 seam: an implementation backed by LuckPerms can replace this without touching
 * the rest of the plugin.
 */
public interface PortalAccessPolicy {

    boolean canEnter(Player player, Portal source);

    default void reload() {
    }
}
