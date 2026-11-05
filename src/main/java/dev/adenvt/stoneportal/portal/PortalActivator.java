package dev.adenvt.stoneportal.portal;

import dev.adenvt.stoneportal.config.PluginConfig;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Orientable;

/**
 * Fills or clears the interior of a registered portal with the configured block.
 */
public final class PortalActivator {

    private PluginConfig config;

    public PortalActivator(PluginConfig config) {
        this.config = config;
    }

    public void applyConfig(PluginConfig config) {
        this.config = config;
    }

    public void light(Portal portal, boolean effects) {
        World world = portal.world();
        if (world == null) {
            return;
        }
        BlockData data = config.blockMaterial().createBlockData();
        if (data instanceof Orientable orientable) {
            orientable.setAxis(portal.shape().blockAxis());
        }
        for (BlockPos pos : portal.shape().interior()) {
            Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
            if (block.getType() == config.blockMaterial()) {
                continue;
            }
            block.setBlockData(data, false);
        }
        if (effects) {
            Location center = center(world, portal);
            world.playSound(center, Sound.BLOCK_PORTAL_TRIGGER, 0.4F, 1.0F);
            world.spawnParticle(Particle.PORTAL, center, 40, 0.5D, 0.5D, 0.5D, 0.1D);
        }
    }

    public void extinguish(Portal portal) {
        World world = portal.world();
        if (world == null) {
            return;
        }
        for (BlockPos pos : portal.shape().interior()) {
            Block block = world.getBlockAt(pos.x(), pos.y(), pos.z());
            if (block.getType() == config.blockMaterial()) {
                block.setType(Material.AIR, false);
            }
        }
    }

    private static Location center(World world, Portal portal) {
        BlockPos center = portal.shape().center();
        return new Location(world, center.x() + 0.5D, center.y() + 0.5D, center.z() + 0.5D);
    }
}
