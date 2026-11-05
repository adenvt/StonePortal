package dev.adenvt.stoneportal.portal;

import org.bukkit.Axis;
import org.bukkit.block.Block;

public record BlockPos(int x, int y, int z) {

    public static BlockPos of(Block block) {
        return new BlockPos(block.getX(), block.getY(), block.getZ());
    }

    public BlockPos add(int dx, int dy, int dz) {
        return new BlockPos(x + dx, y + dy, z + dz);
    }

    public BlockPos add(int[] offset) {
        return new BlockPos(x + offset[0], y + offset[1], z + offset[2]);
    }

    public int get(Axis axis) {
        return switch (axis) {
            case X -> x;
            case Y -> y;
            case Z -> z;
        };
    }
}
