package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.access.PortalAccessPolicy;
import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.economy.TravelCostProvider;
import dev.adenvt.stoneportal.util.Messages;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Redirects a player that steps into a registered stone portal to its paired portal.
 */
public final class PortalTraveler {

    private final StonePortalPlugin plugin;
    private final PortalRegistry registry;
    private final Messages messages;

    private final Map<UUID, Integer> suppressUntil = new HashMap<>();
    private final Map<UUID, BukkitTask> entryTasks = new HashMap<>();
    private final Map<UUID, Integer> insideUntil = new HashMap<>();
    private final Set<UUID> pendingExit = new HashSet<>();

    private PluginConfig config;
    private PortalAccessPolicy accessPolicy;
    private TravelCostProvider costProvider;

    public PortalTraveler(StonePortalPlugin plugin, PortalRegistry registry, Messages messages, PluginConfig config) {
        this.plugin = plugin;
        this.registry = registry;
        this.messages = messages;
        this.config = config;
    }

    public void applyConfig(PluginConfig config) {
        this.config = config;
    }

    public void setProviders(PortalAccessPolicy accessPolicy, TravelCostProvider costProvider) {
        this.accessPolicy = accessPolicy;
        this.costProvider = costProvider;
    }

    public void onPlayerPortal(PlayerPortalEvent event) {
        Portal source = registry.interiorAt(event.getFrom().getBlock());
        if (source == null) {
            return;
        }
        event.setCancelled(true);

        Player player = event.getPlayer();
        if (!mayTravel(player.getUniqueId())) {
            return;
        }
        cross(player, source, true);
    }

    /**
     * Called every tick a player stands in a registered portal, from {@code EntityPortalEnterEvent}
     * (which the listener cancels so vanilla never starts its own countdown). Entry is timed here
     * so a gate behaves the same in creative, where vanilla crosses after a single tick.
     */
    public void enter(Player player, Portal source) {
        UUID playerId = player.getUniqueId();
        insideUntil.put(playerId, Bukkit.getCurrentTick() + 2);

        int delay = config.enterDelayTicks();
        player.setPortalCooldown(delay + 40);
        if (entryTasks.containsKey(playerId) || !mayTravel(playerId)) {
            return;
        }
        if (delay <= 0) {
            cross(player, source, true);
            return;
        }

        BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            entryTasks.remove(playerId);
            if (!player.isOnline()) {
                return;
            }
            if (insideUntil.getOrDefault(playerId, 0) < Bukkit.getCurrentTick()) {
                return;
            }
            if (!mayTravel(playerId)) {
                return;
            }
            cross(player, source, true);
        }, delay);
        entryTasks.put(playerId, task);
    }

    private void cross(Player player, Portal source, boolean explain) {
        TravelPipeline.Outcome outcome = TravelPipeline.evaluate(source, registry.partnerOf(source),
                destination -> accessPolicy.canEnter(player, source),
                destination -> charge(player, source, destination));

        switch (outcome.result()) {
            case TRAVEL -> travel(player, source, outcome.destination());
            case NO_PARTNER -> {
                if (explain) {
                    messages.send(player, "no-partner", "name", source.displayName());
                }
            }
            case DENIED -> {
                if (explain) {
                    messages.send(player, outcome.messageKey(), "name", source.displayName());
                }
            }
        }
    }

    public void checkExit(Player player) {
        UUID playerId = player.getUniqueId();
        if (pendingExit.contains(playerId)
                && registry.interiorAt(player.getLocation().getBlock()) == null) {
            pendingExit.remove(playerId);
        }
    }

    private boolean mayTravel(UUID playerId) {
        Integer until = suppressUntil.get(playerId);
        if (until != null) {
            if (until > Bukkit.getCurrentTick()) {
                return false;
            }
            suppressUntil.remove(playerId);
        }
        return !pendingExit.contains(playerId);
    }

    private boolean charge(Player player, Portal source, Portal destination) {
        Optional<TravelCostProvider.Cost> cost = costProvider.costOf(player, source, destination);
        if (cost.isEmpty() || player.hasPermission("stoneportal.cost.bypass")) {
            return true;
        }
        return costProvider.charge(player, cost.get());
    }

    private void travel(Player player, Portal source, Portal destination) {
        World world = destination.world();
        if (world == null) {
            messages.send(player, "no-partner", "name", source.displayName());
            return;
        }
        if (!config.allowCrossWorld() && !world.getUID().equals(player.getWorld().getUID())) {
            messages.send(player, "cross-world-denied");
            return;
        }

        BlockPos cell = destinationCell(source, destination, player);
        world.getChunkAt(cell.x() >> 4, cell.z() >> 4);
        Location location = exitLocation(source, destination, player, cell);

        suppressUntil.put(player.getUniqueId(), Bukkit.getCurrentTick() + config.cooldownTicks());
        pendingExit.add(player.getUniqueId());
        player.teleportAsync(location);
        messages.send(player, "traveled", "name", destination.displayName(),
                "x", String.valueOf(location.getBlockX()),
                "y", String.valueOf(location.getBlockY()),
                "z", String.valueOf(location.getBlockZ()));
        player.playSound(player.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.5F, 1.0F);
    }

    private BlockPos destinationCell(Portal source, Portal destination, Player player) {
        PortalShape from = source.shape();
        PortalShape to = destination.shape();
        int column = from.normal() == Axis.Z
                ? clamp((int) Math.floor(player.getX() - from.min().x()), 0, from.width() - 1)
                : clamp((int) Math.floor(player.getZ() - from.min().z()), 0, from.width() - 1);
        int row = clamp((int) Math.floor(player.getY() - from.min().y()), 0, from.height() - 1);
        return to.interiorAt(clamp(column, 0, to.width() - 1), clamp(row, 0, to.height() - 1));
    }

    private Location exitLocation(Portal source, Portal destination, Player player, BlockPos cell) {
        World world = destination.world();
        Axis normal = destination.shape().normal();
        int side = exitSide(source, destination, world, player);

        Block preferred = sideBlock(world, cell, normal, side);
        Block fallback = sideBlock(world, cell, normal, -side);
        Block target;
        int facingSide;
        if (isSafeStand(preferred)) {
            target = preferred;
            facingSide = side;
        } else if (isSafeStand(fallback)) {
            target = fallback;
            facingSide = -side;
        } else {
            target = world.getBlockAt(cell.x(), cell.y(), cell.z());
            facingSide = side;
        }
        return new Location(world, target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D,
                yawFacing(normal, facingSide), 0.0F);
    }

    /**
     * The sign is mounted on the side a player reads it from, which is the side they should walk
     * out of. Signs mounted along the plane (older hand-built frames) fall back to the entry side.
     */
    private static int exitSide(Portal source, Portal destination, World world, Player player) {
        BlockPos sign = destination.signPos();
        Block block = world.getBlockAt(sign.x(), sign.y(), sign.z());
        if (block.getBlockData() instanceof WallSign wallSign) {
            Axis normal = destination.shape().normal();
            BlockFace facing = wallSign.getFacing();
            int side = normal == Axis.X ? facing.getModX() : facing.getModZ();
            if (side != 0) {
                return side;
            }
        }
        return entrySide(source, player);
    }

    /** Yaw pointing away from the portal, so the player steps out forwards. */
    static float yawFacing(Axis normal, int side) {
        if (normal == Axis.X) {
            return side > 0 ? 270.0F : 90.0F;
        }
        return side > 0 ? 0.0F : 180.0F;
    }

    private boolean isSafeStand(Block block) {
        return block.isPassable()
                && block.getType() != config.blockMaterial()
                && block.getRelative(BlockFace.UP).isPassable();
    }

    private static Block sideBlock(World world, BlockPos cell, Axis normal, int side) {
        int dx = normal == Axis.X ? side : 0;
        int dz = normal == Axis.Z ? side : 0;
        return world.getBlockAt(cell.x() + dx, cell.y(), cell.z() + dz);
    }

    private static int entrySide(Portal source, Player player) {
        PortalShape shape = source.shape();
        if (shape.normal() == Axis.Z) {
            return player.getZ() >= shape.min().z() + 0.5D ? 1 : -1;
        }
        return player.getX() >= shape.min().x() + 0.5D ? 1 : -1;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
