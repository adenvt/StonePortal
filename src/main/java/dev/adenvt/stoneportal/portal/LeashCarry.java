package dev.adenvt.stoneportal.portal;

import io.papermc.paper.entity.Leashable;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A player who crosses a portal brings the mobs they lead along. Vanilla snaps a lead once the holder is
 * more than 10 blocks away, so the mob has to move in the same tick the player moves and the lead is
 * re-anchored afterwards.
 */
public final class LeashCarry {

    /** Vanilla breaks a lead past 10 blocks; scan wider so nothing is silently left behind. */
    static final double SCAN_RADIUS = 16.0D;

    /** 10 blocks squared: the distance vanilla tolerates before the lead snaps. */
    static final double MAX_DISTANCE_SQUARED = 100.0D;

    private LeashCarry() {
    }

    static boolean shouldCarry(boolean leashed, boolean heldByTraveller, double distanceSquared) {
        return leashed && heldByTraveller && distanceSquared <= MAX_DISTANCE_SQUARED;
    }

    /**
     * @return one leashed entity per travel unit the player holds on a lead, close enough for the leash to
     *         be intact — collected <em>before</em> the player teleports. A leashed mob sitting in a boat is
     *         represented by that mob; {@link #follow} resolves its boat.
     */
    static List<Entity> carriedBy(Player player) {
        Map<Entity, Entity> byUnit = new LinkedHashMap<>();
        Location origin = player.getLocation();
        for (Entity entity : player.getNearbyEntities(SCAN_RADIUS, SCAN_RADIUS, SCAN_RADIUS)) {
            if (!(entity instanceof Leashable leashable) || !leashable.isLeashed()) {
                continue;
            }
            if (!player.equals(leashable.getLeashHolder())) {
                continue;
            }
            double distanceSquared = entity.getLocation().distanceSquared(origin);
            if (!shouldCarry(true, true, distanceSquared)) {
                continue;
            }
            byUnit.putIfAbsent(TravelUnit.rootOf(entity), entity);
        }
        return new ArrayList<>(byUnit.values());
    }

    /**
     * Moves the unit that holds one leashed entity to the player's arrival spot and re-anchors the lead.
     * Teleporting the vehicle (not the mob) keeps a mob that sits in a boat inside its boat, and the
     * re-anchor repairs a leash vanilla may already have snapped on the tick the player moved.
     */
    static void follow(Entity leashed, Player player, Location arrival) {
        Entity root = TravelUnit.rootOf(leashed);
        root.teleportAsync(arrival.clone()).thenAccept(moved -> {
            if (Boolean.FALSE.equals(moved) || !player.isOnline()) {
                return;
            }
            if (leashed instanceof Leashable leashable) {
                leashable.setLeashHolder(player);
            }
        });
    }
}
