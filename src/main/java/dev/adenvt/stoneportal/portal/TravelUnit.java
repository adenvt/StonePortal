package dev.adenvt.stoneportal.portal;

import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A crossing moves a whole unit: the bottom-most vehicle plus everything riding it. Paper cannot keep a
 * passenger mounted through a teleport ({@code TeleportFlag.EntityState.RETAIN_VEHICLE} is dead), but it
 * does keep a vehicle's passengers by default, so the vehicle is always what gets teleported.
 */
public final class TravelUnit {

    /** Recursion guard; vanilla stacks are shallow but a malformed stack must not spin forever. */
    private static final int MAX_DEPTH = 8;

    private TravelUnit() {
    }

    /**
     * @return the bottom-most vehicle of the stack, or the entity itself when it rides nothing
     */
    public static Entity rootOf(Entity entity) {
        Entity root = entity;
        for (int depth = 0; depth < MAX_DEPTH; depth++) {
            Entity vehicle = root.getVehicle();
            if (vehicle == null) {
                return root;
            }
            root = vehicle;
        }
        return root;
    }

    /**
     * @return the root first, then every passenger riding it, recursively
     */
    public static List<Entity> members(Entity root) {
        List<Entity> members = new ArrayList<>();
        collect(root, members, 0);
        return members;
    }

    /**
     * @return the first player riding the unit, or {@code null} for a mob-only unit
     */
    public static Player firstPlayer(Entity root) {
        for (Entity member : members(root)) {
            if (member instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /**
     * How many fares the crossing costs: the paying player plus every living, non-player entity that moves
     * with him. A boat or minecart is a container, not a passenger, so vehicles ride free.
     *
     * @param carried one entity per leashed unit the player drags along
     */
    public static int travellerCount(Entity root, List<Entity> carried) {
        Set<Entity> paid = new LinkedHashSet<>();
        addLiving(members(root), paid);
        for (Entity leashed : carried) {
            addLiving(members(rootOf(leashed)), paid);
        }
        return 1 + paid.size();
    }

    private static void addLiving(List<Entity> members, Set<Entity> paid) {
        for (Entity member : members) {
            if (member instanceof LivingEntity && !(member instanceof Player)) {
                paid.add(member);
            }
        }
    }

    private static void collect(Entity entity, List<Entity> out, int depth) {
        if (depth > MAX_DEPTH) {
            return;
        }
        out.add(entity);
        for (Entity passenger : entity.getPassengers()) {
            collect(passenger, out, depth + 1);
        }
    }
}
