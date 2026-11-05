package dev.adenvt.stoneportal.access;

import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.portal.Portal;
import org.bukkit.entity.Player;

/**
 * Plain Bukkit permission checks. Per-gate nodes are registered when a portal is created,
 * so they default to true and can still be negated per player or group.
 */
public final class PermissionAccessPolicy implements PortalAccessPolicy {

    private final PluginConfig config;

    public PermissionAccessPolicy(PluginConfig config) {
        this.config = config;
    }

    @Override
    public boolean canEnter(Player player, Portal source) {
        if (!player.hasPermission("stoneportal.use")) {
            return false;
        }
        return !config.perGateNode() || player.hasPermission("stoneportal.portal." + source.key());
    }
}
