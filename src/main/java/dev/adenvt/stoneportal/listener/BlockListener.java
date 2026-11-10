package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.PortalRegistry;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;

public final class BlockListener implements Listener {

    private final StonePortalPlugin plugin;

    public BlockListener(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        PortalRegistry registry = plugin.registry();
        if (registry.bySign(block) != null) {
            plugin.manager().handleSignBroken(event.getPlayer(), block);
            return;
        }
        if (registry.interiorAt(block) != null) {
            event.setCancelled(true);
            return;
        }
        if (registry.ringAt(block) != null) {
            plugin.manager().handleRingBroken(block);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.config().denyInteriorPlace()
                && plugin.registry().interiorAt(event.getBlockPlaced()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        if (plugin.config().protectExplosion()) {
            event.blockList().removeIf(this::isPortalPart);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        if (plugin.config().protectExplosion()) {
            event.blockList().removeIf(this::isPortalPart);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (plugin.config().protectFire() && isPortalPart(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        if (plugin.registry().interiorAt(event.getToBlock()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (plugin.config().protectPistons() && event.getBlocks().stream().anyMatch(this::isPortalPart)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (plugin.config().protectPistons() && event.getBlocks().stream().anyMatch(this::isPortalPart)) {
            event.setCancelled(true);
        }
    }

    private boolean isPortalPart(Block block) {
        PortalRegistry registry = plugin.registry();
        return isProtectedPart(registry.interiorAt(block) != null,
                registry.ringAt(block) != null,
                registry.bySign(block) != null);
    }

    /**
     * Every block that belongs to a registered gate: the interior, the frame ring, and the sign that names
     * it. The sign is easy to forget — without it an explosion leaves a lit frame with no name, which the
     * revalidation task then deactivates.
     */
    static boolean isProtectedPart(boolean interior, boolean ring, boolean sign) {
        return interior || ring || sign;
    }
}
