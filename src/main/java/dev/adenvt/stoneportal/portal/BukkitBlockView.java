package dev.adenvt.stoneportal.portal;

import org.bukkit.Material;
import org.bukkit.World;

public final class BukkitBlockView implements BlockView {

    private final World world;

    public BukkitBlockView(World world) {
        this.world = world;
    }

    @Override
    public Material getType(BlockPos pos) {
        return world.getBlockAt(pos.x(), pos.y(), pos.z()).getType();
    }
}
