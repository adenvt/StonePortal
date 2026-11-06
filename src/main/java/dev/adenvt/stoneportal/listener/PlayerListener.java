package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.Portal;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEnterEvent;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerPortalEvent;

public final class PlayerListener implements Listener {

    private final StonePortalPlugin plugin;

    public PlayerListener(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPortal(PlayerPortalEvent event) {
        if (plugin.registry().interiorAt(event.getFrom().getBlock()) == null) {
            plugin.vanillaLinks().retarget(event);
            return;
        }
        plugin.traveler().onPlayerPortal(event);
    }


    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerMove(PlayerMoveEvent event) {
        plugin.traveler().checkExit(event.getPlayer());
    }

    /**
     * Fires for every portal block a player touches. Cancelling it stops vanilla from starting its
     * countdown (one tick in creative); {@link PortalTraveler#enter} then times the crossing.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPortalEnter(EntityPortalEnterEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        Portal source = plugin.registry().interiorAt(event.getLocation().getBlock());
        if (source == null) {
            return;
        }
        event.setCancelled(true);
        plugin.traveler().enter(player, source);
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        if (plugin.registry().interiorAt(event.getFrom().getBlock()) == null) {
            plugin.vanillaLinks().retarget(event);
            return;
        }
        if (!plugin.config().allowEntities()) {
            event.setCancelled(true);
        }
    }
}
