package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.BlockPos;
import dev.adenvt.stoneportal.portal.PortalFrameBuilder;
import dev.adenvt.stoneportal.wand.FrameBuilder;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;

public final class WandListener implements Listener {

    private final StonePortalPlugin plugin;

    public WandListener(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (!plugin.wand().isWand(event.getItemInHand())) {
            return;
        }
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!player.hasPermission("stoneportal.admin")) {
            plugin.messages().send(player, "no-permission");
            return;
        }

        Block target = event.getBlockPlaced();
        World world = target.getWorld();
        BlockPos origin = BlockPos.of(target);
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(origin, player.getFacing());
        if (!hasRoom(world, plan, origin)) {
            plugin.messages().send(player, "wand-blocked");
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            FrameBuilder.build(plugin, world, plan);
            plugin.messages().send(player, "wand-placed",
                    "x", String.valueOf(origin.x()),
                    "y", String.valueOf(origin.y()),
                    "z", String.valueOf(origin.z()));
        });
    }

    /**
     * The placed block is skipped: {@link BlockPlaceEvent} fires after the block is set, and
     * cancelling the event puts the previous state back, so that position is free again.
     */
    private boolean hasRoom(World world, PortalFrameBuilder.Plan plan, BlockPos origin) {
        for (BlockPos pos : plan.ring()) {
            if (pos.equals(origin)) {
                continue;
            }
            Block block = block(world, pos);
            if (!free(block) || isPortalPart(block)) {
                return false;
            }
        }
        for (BlockPos pos : plan.interior()) {
            if (isPortalPart(block(world, pos))) {
                return false;
            }
        }
        return free(block(world, plan.signPos()));
    }

    private boolean isPortalPart(Block block) {
        return plugin.registry().interiorAt(block) != null || plugin.registry().ringAt(block) != null;
    }

    private static boolean free(Block block) {
        Material type = block.getType();
        return type.isAir() || !type.isSolid();
    }

    private static Block block(World world, BlockPos pos) {
        return world.getBlockAt(pos.x(), pos.y(), pos.z());
    }
}
