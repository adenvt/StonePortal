package dev.adenvt.stoneportal.portal;

import org.bukkit.block.BlockFace;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometry for the frame the admin wand builds. The result is exactly what
 * {@link PortalShapeFinder} detects: a 5x6 ring, one block thick, around a 3x4 interior.
 * The odd width gives the frame a centre column, so the sign sits dead centre at the bottom.
 * Pure over {@link BlockPos} so it can be unit tested without a server.
 */
public final class PortalFrameBuilder {

    public static final int WIDTH = 5;
    public static final int HEIGHT = 6;
    public static final int SIGN_COLUMN = 2;
    public static final int SIGN_ROW = 0;

    private PortalFrameBuilder() {
    }

    public record Plan(List<BlockPos> ring, List<BlockPos> interior, BlockPos signPos, BlockFace signFacing) {
    }

    /**
     * @param origin the block the admin placed, used as the frame's bottom corner on their left
     * @param facing the admin's facing; the frame runs to their right and the sign ends up centred
     *               on the front face of the bottom row
     */
    public static Plan plan(BlockPos origin, BlockFace facing) {
        BlockFace dir = cardinal(facing);
        BlockFace front = dir.getOppositeFace();
        int rightX = -dir.getModZ();
        int rightZ = dir.getModX();

        List<BlockPos> ring = new ArrayList<>(2 * WIDTH + 2 * HEIGHT - 4);
        for (int right = 0; right < WIDTH; right++) {
            ring.add(origin.add(rightX * right, 0, rightZ * right));
            ring.add(origin.add(rightX * right, HEIGHT - 1, rightZ * right));
        }
        for (int up = 1; up < HEIGHT - 1; up++) {
            ring.add(origin.add(0, up, 0));
            ring.add(origin.add(rightX * (WIDTH - 1), up, rightZ * (WIDTH - 1)));
        }

        List<BlockPos> interior = new ArrayList<>((WIDTH - 2) * (HEIGHT - 2));
        for (int up = 1; up < HEIGHT - 1; up++) {
            for (int right = 1; right < WIDTH - 1; right++) {
                interior.add(origin.add(rightX * right, up, rightZ * right));
            }
        }

        BlockPos signPos = origin.add(
                rightX * SIGN_COLUMN + front.getModX(),
                SIGN_ROW,
                rightZ * SIGN_COLUMN + front.getModZ());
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
