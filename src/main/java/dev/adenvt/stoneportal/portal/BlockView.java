package dev.adenvt.stoneportal.portal;

import org.bukkit.Material;

/**
 * Read-only view of the blocks the shape finder needs, so the algorithm can run
 * without a live server.
 */
public interface BlockView {

    Material getType(BlockPos pos);
}
