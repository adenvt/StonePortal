package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.StonePortalPlugin;
import io.papermc.paper.entity.poi.PoiSearchResult;
import io.papermc.paper.entity.poi.PoiTypes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;

/**
 * Keeps a vanilla portal trip out of a stone portal.
 * <p>
 * Vanilla links a trip to the closest {@code nether_portal} point of interest, and a lit stone
 * portal interior is made of exactly those blocks, so a vanilla portal nearby will happily deposit
 * a player inside one of our frames. The destination search runs <em>after</em> the portal event,
 * so the trip can be re-pointed at the nearest portal that is not ours; when every candidate is
 * ours, the trip is cancelled — otherwise vanilla builds an obsidian portal next to our gate.
 */
public final class VanillaPortalLinker {

    private final StonePortalPlugin plugin;

    public VanillaPortalLinker(StonePortalPlugin plugin) {
        this.plugin = plugin;
    }

    public void retarget(PlayerPortalEvent event) {
        retarget(
                event.getFrom(),
                event.getTo(),
                event.getSearchRadius(),
                event::setTo,
                event::setSearchRadius,
                event::setCancelled);
    }

    public void retarget(EntityPortalEvent event) {
        retarget(
                event.getFrom(),
                event.getTo(),
                event.getSearchRadius(),
                event::setTo,
                event::setSearchRadius,
                event::setCancelled);
    }

    private void retarget(
            Location from,
            Location origin,
            int searchRadius,
            Consumer<Location> setTo,
            IntConsumer setRadius,
            Consumer<Boolean> cancel) {
        if (from.getBlock().getType() != Material.NETHER_PORTAL) {
            return;
        }
        if (origin == null || origin.getWorld() == null) {
            return;
        }
        World world = origin.getWorld();
        int radius = Math.max(1, searchRadius);

        List<PoiSearchResult> found = new ArrayList<>(
                world.locateAllPoiInRange(origin, type -> type.key().equals(PoiTypes.NETHER_PORTAL.key()), radius));
        if (found.isEmpty()) {
            return;
        }
        found.sort(Comparator.comparingDouble(result -> squareDistance(result, origin)));

        List<VanillaPortalLink.Candidate> candidates = found.stream()
                .map(result -> new VanillaPortalLink.Candidate(
                        Math.sqrt(squareDistance(result, origin)),
                        plugin.registry().interiorAt(result.location().getBlock()) != null))
                .toList();

        VanillaPortalLink.Decision decision = VanillaPortalLink.choose(candidates, radius);
        if (decision.refuse()) {
            cancel.accept(true);
            return;
        }
        if (decision.targetIndex() >= 0) {
            setTo.accept(found.get(decision.targetIndex()).location());
        }
        if (decision.searchRadius() != radius) {
            setRadius.accept(decision.searchRadius());
        }
    }

    private static double squareDistance(PoiSearchResult result, Location origin) {
        return result.location().distanceSquared(origin);
    }
}
