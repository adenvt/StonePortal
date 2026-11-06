package dev.adenvt.stoneportal.portal;

import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometry for the frame the admin wand builds. The result is exactly what
 * {@link PortalShapeFinder} detects: a 5x5 ring, one block thick, around a 3x3 interior.
 * Vanilla deletes nether portal blocks whose interior is under 2 wide or 3 tall, so 3x3 is the
 * smallest interior that stays lit.
 * The odd width gives the frame a centre column, so the sign sits dead centre on the top row.
 * Pure over {@link BlockPos} so it can be unit tested without a server.
 */
public final class PortalFrameBuilder {

    public static final int WIDTH = 5;
    public static final int HEIGHT = 5;
    /** The placed block is the bottom-centre ring block, so the frame reaches this far each way. */
    public static final int HALF_WIDTH = WIDTH / 2;

    private PortalFrameBuilder() {
    }

    public record Plan(List<BlockPos> ring, List<BlockPos> interior, BlockPos signPos, BlockFace signFacing) {
    }

    /**
     * @param origin the block the admin placed, used as the frame's bottom-centre ring block
     * @param facing the admin's facing; the frame spreads evenly to their left and right and the
     *               sign sits on the front face of the top centre block
     */
    public static Plan plan(BlockPos origin, BlockFace facing) {
        BlockFace dir = cardinal(facing);
        BlockFace front = dir.getOppositeFace();
        int rightX = -dir.getModZ();
        int rightZ = dir.getModX();

        List<BlockPos> ring = new ArrayList<>(2 * WIDTH + 2 * HEIGHT - 4);
        for (int right = -HALF_WIDTH; right <= HALF_WIDTH; right++) {
            ring.add(origin.add(rightX * right, 0, rightZ * right));
            ring.add(origin.add(rightX * right, HEIGHT - 1, rightZ * right));
        }
        for (int up = 1; up < HEIGHT - 1; up++) {
            ring.add(origin.add(rightX * -HALF_WIDTH, up, rightZ * -HALF_WIDTH));
            ring.add(origin.add(rightX * HALF_WIDTH, up, rightZ * HALF_WIDTH));
        }

        List<BlockPos> interior = new ArrayList<>((WIDTH - 2) * (HEIGHT - 2));
        for (int up = 1; up < HEIGHT - 1; up++) {
            for (int right = -HALF_WIDTH + 1; right <= HALF_WIDTH - 1; right++) {
                interior.add(origin.add(rightX * right, up, rightZ * right));
            }
        }

        BlockPos signPos = origin.add(front.getModX(), HEIGHT - 1, front.getModZ());
        return new Plan(List.copyOf(ring), List.copyOf(interior), signPos, front);
    }

    /** Collapses diagonals and vertical facings onto the four horizontal directions. */
    public static BlockFace cardinal(BlockFace face) {
        int x = face.getModX();
        int z = face.getModZ();
        if (x == 0 && z == 0) {
            return BlockFace.NORTH;
        }
        if (Math.abs(x) >= Math.abs(z)) {
            return x > 0 ? BlockFace.EAST : BlockFace.WEST;
        }
        return z > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }
}
