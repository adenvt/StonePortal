package dev.adenvt.stoneportal.wand;

import dev.adenvt.stoneportal.StonePortalPlugin;
import dev.adenvt.stoneportal.portal.BlockPos;
import dev.adenvt.stoneportal.portal.PortalFrameBuilder;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.block.data.type.WallSign;
import org.bukkit.block.sign.Side;

import java.util.Set;

/**
 * Writes a {@link PortalFrameBuilder.Plan} into the world: ring blocks, cleared interior and a
 * wall sign carrying the configured keyword on line one.
 */
public final class FrameBuilder {

    private static final Material SIGN_MATERIAL = Material.OAK_WALL_SIGN;

    private FrameBuilder() {
    }

    public static void build(StonePortalPlugin plugin, World world, PortalFrameBuilder.Plan plan) {
        Material frame = frameMaterial(plugin.config().frameMaterials());
        for (BlockPos pos : plan.ring()) {
            block(world, pos).setType(frame, false);
        }
        for (BlockPos pos : plan.interior()) {
            block(world, pos).setType(Material.AIR, false);
        }

        Block signBlock = block(world, plan.signPos());
        WallSign data = (WallSign) SIGN_MATERIAL.createBlockData();
        data.setFacing(plan.signFacing());
        signBlock.setBlockData(data, false);
        if (signBlock.getState() instanceof Sign sign) {
            sign.getSide(Side.FRONT).line(0, Component.text(plugin.config().signKeyword()));
            sign.update(true, false);
        }
    }

    private static Material frameMaterial(Set<Material> configured) {
        return configured.contains(Material.STONE_BRICKS) ? Material.STONE_BRICKS : configured.iterator().next();
    }

    private static Block block(World world, BlockPos pos) {
        return world.getBlockAt(pos.x(), pos.y(), pos.z());
    }
}
