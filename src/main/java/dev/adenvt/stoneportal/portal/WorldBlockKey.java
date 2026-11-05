package dev.adenvt.stoneportal.portal;

import org.bukkit.block.Block;

import java.util.UUID;

public record WorldBlockKey(UUID worldId, int x, int y, int z) {

    public static WorldBlockKey of(Block block) {
        return new WorldBlockKey(block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
    }

    public static WorldBlockKey of(UUID worldId, BlockPos pos) {
        return new WorldBlockKey(worldId, pos.x(), pos.y(), pos.z());
    }
}
