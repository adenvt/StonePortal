package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.bukkit.Axis;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

class PortalShapeFinderTest {

    private static final Set<Material> STONE = Set.of(Material.STONE_BRICKS);

    private static final PortalShapeFinder FINDER = new PortalShapeFinder(STONE, 2, 21, 3, 21);

    @Test
    void findsMinimalFrame() {
        Optional<PortalShapeFinder.Located> found =
                FINDER.find(frame(Axis.Z, 2, 3, Material.STONE_BRICKS), anchor(Axis.Z));

        assertTrue(found.isPresent());
        PortalShape shape = found.get().shape();
        assertEquals(Axis.Z, shape.normal());
        assertEquals(2, shape.width());
        assertEquals(3, shape.height());
        assertEquals(new BlockPos(0, 0, 0), shape.min());
        assertEquals(new BlockPos(1, 2, 0), shape.max());
    }

    @Test
    void findsWidestAllowedFrame() {
        Optional<PortalShapeFinder.Located> found =
                FINDER.find(frame(Axis.Z, 21, 21, Material.STONE_BRICKS), anchor(Axis.Z));

        assertTrue(found.isPresent());
        assertEquals(21, found.get().shape().width());
        assertEquals(21, found.get().shape().height());
    }

    @Test
    void findsFrameOnTheOtherPlane() {
        Optional<PortalShapeFinder.Located> found =
                FINDER.find(frame(Axis.X, 3, 4, Material.STONE_BRICKS), anchor(Axis.X));

        assertTrue(found.isPresent());
        assertEquals(Axis.X, found.get().shape().normal());
        assertEquals(3, found.get().shape().width());
        assertEquals(4, found.get().shape().height());
    }

    @Test
    void rejectsMissingCorner() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        grid.clear(cell(Axis.Z, -1, -1));

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void rejectsHoleInRing() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        grid.clear(cell(Axis.Z, 2, 1));

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void rejectsTwoBlockThickInterior() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        grid.set(0, 0, 1, Material.STONE_BRICKS);

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void rejectsLiquidInside() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        grid.set(0, 0, 0, Material.WATER);

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void rejectsWrongFrameMaterial() {
        Grid grid = frame(Axis.Z, 2, 3, Material.OBSIDIAN);

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void rejectsFrameWithOutOfRangeSize() {
        Grid grid = frame(Axis.Z, 22, 3, Material.STONE_BRICKS);

        assertTrue(FINDER.find(grid, anchor(Axis.Z)).isEmpty());
    }

    @Test
    void acceptsAlreadyLitPortal() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        grid.set(0, 0, 0, Material.NETHER_PORTAL);
        grid.set(1, 0, 0, Material.NETHER_PORTAL);

        Optional<PortalShapeFinder.Located> found = FINDER.find(grid, anchor(Axis.Z));

        assertTrue(found.isPresent());
    }

    @Test
    void findsTheFrameTheWandBuilds() {
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(new BlockPos(0, 64, 0), BlockFace.NORTH);

        Grid grid = new Grid();
        for (BlockPos pos : plan.ring()) {
            grid.set(pos, Material.STONE_BRICKS);
        }

        BlockFace support = plan.signFacing().getOppositeFace();
        BlockPos anchor = plan.signPos().add(support.getModX(), 0, support.getModZ());
        Optional<PortalShapeFinder.Located> found = FINDER.find(grid, anchor);

        assertTrue(found.isPresent());
        PortalShape shape = found.get().shape();
        assertEquals(3, shape.width());
        assertEquals(3, shape.height());
        assertEquals(new HashSet<>(plan.interior()), new HashSet<>(shape.interior()));
    }

    @Test
    void stillValidFollowsTheStoredGeometry() {
        Grid grid = frame(Axis.Z, 2, 3, Material.STONE_BRICKS);
        PortalShape shape = FINDER.find(grid, anchor(Axis.Z)).orElseThrow().shape();

        assertTrue(FINDER.stillValid(grid, shape));

        grid.set(0, 0, 0, Material.NETHER_PORTAL);
        assertTrue(FINDER.stillValid(grid, shape));

        grid.clear(cell(Axis.Z, 2, 1));
        assertFalse(FINDER.stillValid(grid, shape));
    }

    private static Grid frame(Axis normal, int width, int height, Material material) {
        Grid grid = new Grid();
        for (int column = -1; column <= width; column++) {
            for (int row = -1; row <= height; row++) {
                boolean perimeter = column == -1 || column == width || row == -1 || row == height;
                if (perimeter) {
                    grid.set(cell(normal, column, row), material);
                }
            }
        }
        return grid;
    }

    private static BlockPos anchor(Axis normal) {
        return cell(normal, -1, 0);
    }

    private static BlockPos cell(Axis normal, int column, int row) {
        return normal == Axis.Z ? new BlockPos(column, row, 0) : new BlockPos(0, row, column);
    }

    private static final class Grid implements BlockView {

        private final Map<BlockPos, Material> blocks = new HashMap<>();

        void set(int x, int y, int z, Material material) {
            blocks.put(new BlockPos(x, y, z), material);
        }

        void set(BlockPos pos, Material material) {
            blocks.put(pos, material);
        }

        void clear(BlockPos pos) {
            blocks.remove(pos);
        }

        @Override
        public Material getType(BlockPos pos) {
            return blocks.getOrDefault(pos, Material.AIR);
        }
    }
}
