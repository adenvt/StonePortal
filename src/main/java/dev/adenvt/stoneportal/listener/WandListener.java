package dev.adenvt.stoneportal.listener;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.BlockPos;
import dev.adenvt.stoneportal.portal.Portal;
import dev.adenvt.stoneportal.portal.PortalFrameBuilder;
import dev.adenvt.stoneportal.portal.PortalShape;
import dev.adenvt.stoneportal.wand.FrameBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.util.Vector;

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
        if (overlapsPortal(world, plan)) {
            plugin.messages().send(player, "wand-portal-blocked");
            return;
        }
        if (!plugin.config().wandClearBlocks() && !hasRoom(world, plan, origin)) {
            plugin.messages().send(player, "wand-blocked");
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> {
            FrameBuilder.build(plugin, world, plan);
            plugin.messages()
                    .send(
                            player,
                            "wand-placed",
                            "x",
                            String.valueOf(origin.x()),
                            "y",
                            String.valueOf(origin.y()),
                            "z",
                            String.valueOf(origin.z()));
        });
    }

    /**
     * The wand works like a creative pickaxe: left-clicking breaks the block instantly, with no
     * drops. On a portal it clears the whole gate instead, and on a frame that is not registered
     * yet (a wand frame whose sign has no name) it detects and clears the whole frame.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onLeftClick(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.LEFT_CLICK_BLOCK && action != Action.LEFT_CLICK_AIR) {
            return;
        }
        if (event.getHand() != null && event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!plugin.wand().isWand(player.getInventory().getItemInMainHand())) {
            return;
        }
        if (!player.hasPermission("stoneportal.admin")) {
            plugin.messages().send(player, "no-permission");
            return;
        }

        if (action == Action.LEFT_CLICK_BLOCK) {
            Block block = event.getClickedBlock();
            if (block == null) {
                return;
            }
            event.setCancelled(true);
            Portal portal = portalAt(block);
            if (portal != null) {
                breakPortal(player, portal);
                return;
            }
            Optional<PortalShape> frame = plugin.manager().detectFrame(block.getWorld(), BlockPos.of(block));
            if (frame.isPresent()) {
                destroyFrame(block.getWorld(), frame.get());
                return;
            }
            breakBlock(block);
            return;
        }

        Portal portal = portalOnRay(player);
        if (portal != null) {
            event.setCancelled(true);
            breakPortal(player, portal);
            return;
        }
        PortalShape frame = frameOnRay(player);
        if (frame != null) {
            event.setCancelled(true);
            destroyFrame(player.getWorld(), frame);
        }
    }

    private void breakPortal(Player player, Portal portal) {
        World world = player.getWorld();
        BlockPos signPos = portal.signPos();
        Block sign = world.getBlockAt(signPos.x(), signPos.y(), signPos.z());
        plugin.manager().handleSignBroken(player, sign);
        FrameBuilder.destroy(world, portal.shape(), signPos);
    }

    private void destroyFrame(World world, PortalShape shape) {
        FrameBuilder.destroy(world, shape, wallSign(world, shape));
    }

    /** Finds the wall sign attached to the top of a frame, or {@code null} when there is none. */
    private BlockPos wallSign(World world, PortalShape shape) {
        BlockPos topCentre = shape.interiorAt(shape.width() / 2, shape.height());
        int dx = shape.normal() == Axis.X ? 1 : 0;
        int dz = shape.normal() == Axis.Z ? 1 : 0;
        BlockPos[] sides = {topCentre.add(dx, 0, dz), topCentre.add(-dx, 0, -dz)};
        for (BlockPos pos : sides) {
            if (Tag.WALL_SIGNS.isTagged(block(world, pos).getType())) {
                return pos;
            }
        }
        return null;
    }

    private void breakBlock(Block block) {
        if (!block.getType().isAir()) {
            block.setType(Material.AIR, false);
        }
    }

    private Portal portalAt(Block block) {
        Portal portal = plugin.registry().bySign(block);
        if (portal == null) {
            portal = plugin.registry().ringAt(block);
        }
        if (portal == null) {
            portal = plugin.registry().interiorAt(block);
        }
        return portal;
    }

    /**
     * Walks the player's view ray up to the interaction range and returns the first portal
     * interior it crosses. Air is passed through; any other block stops the search, so the ray
     * cannot see a gate through a wall.
     */
    private Portal portalOnRay(Player player) {
        for (Block block : rayBlocks(player)) {
            Portal portal = plugin.registry().interiorAt(block);
            if (portal != null) {
                return portal;
            }
        }
        return null;
    }

    /** Same as {@link #portalOnRay} but for frames that are not registered yet. */
    private PortalShape frameOnRay(Player player) {
        for (Block block : rayBlocks(player)) {
            if (!block.getType().isAir()) {
                continue;
            }
            Optional<PortalShape> frame = plugin.manager().detectFrame(block.getWorld(), BlockPos.of(block));
            if (frame.isPresent()) {
                return frame.get();
            }
        }
        return null;
    }

    /**
     * Blocks the view ray passes through until it meets something opaque. Portal blocks count as
     * pass-through, since a lit gate is not a wall.
     */
    private List<Block> rayBlocks(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection().normalize();
        List<Block> blocks = new ArrayList<>();
        for (double distance = 0.5D; distance <= 5.5D; distance += 0.25D) {
            Block block = eye.clone().add(direction.clone().multiply(distance)).getBlock();
            if (!blocks.isEmpty() && blocks.get(blocks.size() - 1).equals(block)) {
                continue;
            }
            blocks.add(block);
            if (!block.getType().isAir() && block.getType() != plugin.config().blockMaterial()) {
                break;
            }
        }
        return blocks;
    }

    /**
     * Dropping the wand means "wand off": the drop is cancelled and every wand leaves the
     * inventory, so nothing is left on the ground for someone else to pick up. The removal is
     * deferred one tick because Bukkit returns a cancelled drop to the inventory only after the
     * event handlers have run.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!plugin.wand().isWand(event.getItemDrop().getItemStack())) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (plugin.wand().removeFrom(player) > 0) {
                plugin.messages().send(player, "wand-ended");
            }
        });
    }

    /**
     * Registered portals are never overwritten, whatever {@code wand.clear-blocks} says: the
     * frame's ring, interior and sign slot are all claimed space.
     */
    private boolean overlapsPortal(World world, PortalFrameBuilder.Plan plan) {
        for (BlockPos pos : plan.ring()) {
            if (isPortalPart(block(world, pos))) {
                return true;
            }
        }
        for (BlockPos pos : plan.interior()) {
            if (isPortalPart(block(world, pos))) {
                return true;
            }
        }
        return isPortalPart(block(world, plan.signPos()));
    }

    /**
     * Only used when {@code wand.clear-blocks} is off. The placed block is skipped:
     * {@link BlockPlaceEvent} fires after the block is set, and cancelling the event puts the
     * previous state back, so that position is free again.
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
        return plugin.registry().interiorAt(block) != null
                || plugin.registry().ringAt(block) != null
                || plugin.registry().bySign(block) != null;
    }

    private static boolean free(Block block) {
        Material type = block.getType();
        return type.isAir() || !type.isSolid();
    }

    private static Block block(World world, BlockPos pos) {
        return world.getBlockAt(pos.x(), pos.y(), pos.z());
    }
}
