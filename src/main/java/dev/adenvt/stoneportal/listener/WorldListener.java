package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;

public final class WorldListener implements Listener {

    private final StonePortalPlugin plugin;

    public WorldListener(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        plugin.manager().revalidateAll();
    }
}
