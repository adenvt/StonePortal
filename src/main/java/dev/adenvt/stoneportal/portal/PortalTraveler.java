package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.access.PortalAccessPolicy;
import dev.adenvt.stoneportal.config.PluginConfig;
import dev.adenvt.stoneportal.economy.TravelCostProvider;
import dev.adenvt.stoneportal.util.Messages;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Axis;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.scheduler.BukkitTask;

/**
 * Redirects a travel unit — a player, a mob, or a vehicle with its passengers — that steps into a
 * registered stone portal to its paired portal.
 */
public final class PortalTraveler {

    private final StonePortalPlugin plugin;
    private final PortalRegistry registry;
    private final Messages messages;

    private final Map<UUID, Integer> suppressUntil = new HashMap<>();
    private final EntryCountdown<BukkitTask> entries = new EntryCountdown<>();
    private final Map<UUID, Integer> crossedUntil = new HashMap<>();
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
     * <p>
     * The countdown belongs to the gate that armed it: a player who runs straight from one gate into
     * another swaps the countdown for the second gate instead of being crossed by the first one's,
     * and a countdown only crosses while the player still stands in the gate that armed it.
     */
    public void enter(Player player, Portal source) {
        UUID playerId = player.getUniqueId();
        int delay = config.enterDelayTicks();
        player.setPortalCooldown(delay + 40);

        if (entries.armedFor(playerId, source) || !mayTravel(playerId)) {
            return;
        }
        if (delay <= 0) {
            cross(player, source, true);
            return;
        }

        BukkitTask task = Bukkit.getScheduler()
                .runTaskLater(
                        plugin,
                        () -> {
                            if (!entries.complete(playerId, source)) {
                                return; // a later gate replaced this countdown and arms its own
                            }
                            if (!player.isOnline() || !mayTravel(playerId)) {
                                return;
                            }
                            if (!source.equals(
                                    registry.interiorAt(player.getLocation().getBlock()))) {
                                return; // standing somewhere else now; that gate counts down for itself
                            }
                            cross(player, source, true);
                        },
                        delay);

        BukkitTask replaced = entries.arm(playerId, source, task);
        if (replaced != null) {
            replaced.cancel();
        }
    }

    /**
     * Crosses a non-player travel unit that stepped into a registered portal: a mob on foot, or a boat and
     * everything riding it. A unit with no player in it is skipped when {@code portal.allow-entities} is
     * off; a unit carrying a player always crosses, and pays and is access-checked as that player.
     *
     * @return true when the unit was moved
     */
    public boolean entityEnter(Entity entity, Portal source) {
        if (entity instanceof Player) {
            return false;
        }
        Entity root = TravelUnit.rootOf(entity);
        if (root != entity) {
            return false; // the vehicle drives its own trip; a rider is never moved on its own
        }
        Player rider = TravelUnit.firstPlayer(root);
        if (rider == null && !config.allowEntities()) {
            return false;
        }
        if (recentlyCrossed(root.getUniqueId())) {
            return false; // already crossed in this pass
        }
        return travelUnit(root, source, rider, false);
    }

    /**
     * Vanilla arms {@code Entity#getPortalCooldown} on mere contact, so it cannot be used to tell whether
     * we already moved an entity. This map is the plugin's own record of that.
     */
    private boolean recentlyCrossed(UUID entityId) {
        Integer until = crossedUntil.get(entityId);
        if (until == null) {
            return false;
        }
        if (until > Bukkit.getCurrentTick()) {
            return true;
        }
        crossedUntil.remove(entityId);
        return false;
    }

    private void cross(Player player, Portal source, boolean explain) {
        travelUnit(TravelUnit.rootOf(player), source, player, explain);
    }

    /**
     * @param rider   the player inside the unit, used for access, fare and messages, or null
     * @param explain whether the player should be told why nothing happened
     */
    private boolean travelUnit(Entity root, Portal source, Player rider, boolean explain) {
        List<Entity> unit = TravelUnit.members(root);
        List<Entity> carried = rider != null && config.allowCarryLeashed() ? LeashCarry.carriedBy(rider) : List.of();
        int travellers = rider == null ? 1 : TravelUnit.travellerCount(root, carried);

        TravelPipeline.Outcome outcome = TravelPipeline.evaluate(
                source,
                registry.partnerOf(source),
                destination -> rider == null || accessPolicy.canEnter(rider, source),
                destination -> rider == null || charge(rider, source, destination, travellers));

        switch (outcome.result()) {
            case TRAVEL -> {
                return moveUnit(root, source, outcome.destination(), rider, unit, carried);
            }
            case NO_PARTNER -> {
                if (explain && rider != null) {
                    messages.send(rider, "no-partner", "name", source.displayName());
                }
                return false;
            }
            case DENIED -> {
                if (explain && rider != null) {
                    messages.send(
                            rider,
                            outcome.messageKey(),
                            "name",
                            source.displayName(),
                            "mobs",
                            String.valueOf(Math.max(0, travellers - 1)));
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * Runs on every move. Both pieces of state it clears are rare, so the guards come before the
     * registry lookup that would otherwise tax every step.
     */
    public void checkExit(Player player) {
        UUID playerId = player.getUniqueId();
        if (!entries.hasPending(playerId) && !pendingExit.contains(playerId)) {
            return;
        }
        if (registry.interiorAt(player.getLocation().getBlock()) != null) {
            return;
        }
        pendingExit.remove(playerId);
        BukkitTask pending = entries.take(playerId);
        if (pending != null) {
            pending.cancel();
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

    /**
     * @param travellers player plus the living mobs he brings; the provider's price is for one traveller
     */
    private boolean charge(Player player, Portal source, Portal destination, int travellers) {
        Optional<TravelCostProvider.Cost> cost = costProvider.costOf(player, source, destination);
        if (cost.isEmpty() || player.hasPermission("stoneportal.cost.bypass")) {
            return true;
        }
        return costProvider.charge(player, cost.get().times(travellers));
    }

    /**
     * Moves the whole unit to the partner gate. The root is what gets teleported: Paper keeps a vehicle's
     * passengers by default but can never keep a passenger mounted, so moving a rider on its own would dump
     * it out of the boat.
     */
    private boolean moveUnit(
            Entity root, Portal source, Portal destination, Player rider, List<Entity> unit, List<Entity> carried) {
        World world = destination.world();
        if (world == null) {
            if (rider != null) {
                messages.send(rider, "no-partner", "name", source.displayName());
            }
            return false;
        }
        Entity probe = rider != null ? rider : root;
        if (!config.allowCrossWorld() && !world.getUID().equals(probe.getWorld().getUID())) {
            if (rider != null) {
                messages.send(rider, "cross-world-denied");
            }
            return false;
        }

        Location from = probe.getLocation();
        BlockPos cell = TravelGeometry.destinationCell(
                source.shape(), destination.shape(), from.getX(), from.getY(), from.getZ());
        world.getChunkAt(cell.x() >> 4, cell.z() >> 4);
        Location arrival = exitLocation(source, destination, from.getX(), from.getZ(), cell);

        for (Entity member : unit) {
            member.setPortalCooldown(config.cooldownTicks());
            crossedUntil.put(member.getUniqueId(), Bukkit.getCurrentTick() + config.cooldownTicks());
        }
        if (rider != null) {
            suppressUntil.put(rider.getUniqueId(), Bukkit.getCurrentTick() + config.cooldownTicks());
            pendingExit.add(rider.getUniqueId());
        }

        root.teleportAsync(arrival).thenAccept(moved -> {
            if (Boolean.TRUE.equals(moved)) {
                carried.forEach(entity -> LeashCarry.follow(entity, rider, arrival));
                return;
            }
            // Documented Paper limitation: a unit cannot cross a world boundary in one teleport.
            // Take it apart, move every piece, and let the passengers remount by themselves.
            unit.forEach(Entity::eject);
            unit.forEach(member -> member.teleportAsync(arrival.clone()));
            carried.forEach(entity -> LeashCarry.follow(entity, rider, arrival));
        });

        if (rider != null) {
            messages.send(
                    rider,
                    "traveled",
                    "name",
                    destination.displayName(),
                    "x",
                    String.valueOf(arrival.getBlockX()),
                    "y",
                    String.valueOf(arrival.getBlockY()),
                    "z",
                    String.valueOf(arrival.getBlockZ()));
            rider.playSound(rider.getLocation(), Sound.BLOCK_PORTAL_TRAVEL, 0.5F, 1.0F);
        }
        return true;
    }

    private Location exitLocation(Portal source, Portal destination, double fromX, double fromZ, BlockPos cell) {
        World world = destination.world();
        Axis normal = destination.shape().normal();
        int side = exitSide(source, destination, world, fromX, fromZ);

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
        return new Location(
                world, target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, yawFacing(normal, facingSide), 0.0F);
    }

    /**
     * The sign is mounted on the side a player reads it from, which is the side they should walk out of.
     * Signs mounted along the plane (older hand-built frames) fall back to the entry side.
     */
    private static int exitSide(Portal source, Portal destination, World world, double fromX, double fromZ) {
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
        return TravelGeometry.entrySide(source.shape(), fromX, fromZ);
    }

    /** Yaw pointing away from the portal, so the traveller steps out forwards. */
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
}
