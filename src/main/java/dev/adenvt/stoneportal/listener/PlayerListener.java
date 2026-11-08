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
     * Fires for every portal block an entity touches. Cancelling it stops vanilla from starting its own
     * countdown (one tick in creative); the crossing is timed here for players and done immediately for
     * every other entity, vehicle included.
     */
    @EventHandler(ignoreCancelled = true)
    public void onPortalEnter(EntityPortalEnterEvent event) {
        Portal source = plugin.registry().interiorAt(event.getLocation().getBlock());
        if (source == null) {
            return;
        }
        if (event.getEntity() instanceof Player player) {
            event.setCancelled(true);
            plugin.traveler().enter(player, source);
            return;
        }
        event.setCancelled(true);
        plugin.traveler().entityEnter(event.getEntity(), source);
    }

    /**
     * A registered stone portal must never hand an entity to vanilla: vanilla resolves the trip to the
     * closest {@code nether_portal} POI — the Nether — instead of the paired gate.
     */
    @EventHandler(ignoreCancelled = true)
    public void onEntityPortal(EntityPortalEvent event) {
        if (event.getEntity() instanceof Player) {
            return;
        }
        Portal source = plugin.registry().interiorAt(event.getFrom().getBlock());
        if (source == null) {
            plugin.vanillaLinks().retarget(event);
            return;
        }
        event.setCancelled(true);
        plugin.traveler().entityEnter(event.getEntity(), source);
    }
}
