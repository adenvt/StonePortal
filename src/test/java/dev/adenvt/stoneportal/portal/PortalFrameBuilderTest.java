package dev.adenvt.stoneportal.portal;

import org.bukkit.block.BlockFace;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalFrameBuilderTest {

    private static final BlockPos ORIGIN = new BlockPos(0, 64, 0);

    @Test
    void ringAndInteriorHaveExpectedSizesAndDoNotOverlap() {
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);

        assertEquals(16, plan.ring().size());
        assertEquals(9, plan.interior().size());
        assertEquals(16, new HashSet<>(plan.ring()).size());
        assertEquals(9, new HashSet<>(plan.interior()).size());

        Set<BlockPos> ring = new HashSet<>(plan.ring());
        assertTrue(plan.interior().stream().noneMatch(ring::contains));
    }

    @Test
    void northFacingPlanHasAllFourCornersInTheRing() {
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);
        Set<BlockPos> ring = new HashSet<>(plan.ring());

        assertTrue(ring.contains(new BlockPos(-2, 64, 0)));
        assertTrue(ring.contains(new BlockPos(2, 64, 0)));
        assertTrue(ring.contains(new BlockPos(-2, 68, 0)));
        assertTrue(ring.contains(new BlockPos(2, 68, 0)));
    }

    @Test
    void thePlacedBlockIsTheBottomCentreOfTheRing() {
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);
        Set<BlockPos> ring = new HashSet<>(plan.ring());

        assertTrue(ring.contains(ORIGIN));
        assertTrue(ring.contains(new BlockPos(-2, 64, 0)));
        assertTrue(ring.contains(new BlockPos(2, 64, 0)));
        assertFalse(plan.interior().contains(ORIGIN));
    }

    @Test
    void northAndEastPlansStayInTheirPlane() {
        PortalFrameBuilder.Plan north = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);
        assertTrue(north.ring().stream().allMatch(pos -> pos.z() == 0));
        assertTrue(north.interior().stream().allMatch(pos -> pos.z() == 0));

        PortalFrameBuilder.Plan east = PortalFrameBuilder.plan(ORIGIN, BlockFace.EAST);
        assertTrue(east.ring().stream().allMatch(pos -> pos.x() == 0));
        assertTrue(east.interior().stream().allMatch(pos -> pos.x() == 0));
    }

    @Test
    void interiorIsThreeWideAndThreeTall() {
        PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);
        Set<BlockPos> interior = new HashSet<>(plan.interior());

        assertEquals(3, interior.stream().mapToInt(BlockPos::x).distinct().count());
        assertEquals(3, interior.stream().mapToInt(BlockPos::y).distinct().count());
        assertTrue(interior.contains(new BlockPos(-1, 65, 0)));
        assertTrue(interior.contains(new BlockPos(1, 67, 0)));
    }

    @Test
    void signSitsCentredOnThePlayerSideOfTheTopRow() {
        PortalFrameBuilder.Plan north = PortalFrameBuilder.plan(ORIGIN, BlockFace.NORTH);
        assertEquals(new BlockPos(0, 68, 1), north.signPos());
        assertEquals(BlockFace.SOUTH, north.signFacing());

        PortalFrameBuilder.Plan east = PortalFrameBuilder.plan(ORIGIN, BlockFace.EAST);
        assertEquals(new BlockPos(-1, 68, 0), east.signPos());
        assertEquals(BlockFace.WEST, east.signFacing());
    }

    @Test
    void signPosIsSupportedByARingBlock() {
        for (BlockFace facing : new BlockFace[]{BlockFace.NORTH, BlockFace.EAST, BlockFace.SOUTH, BlockFace.WEST}) {
            PortalFrameBuilder.Plan plan = PortalFrameBuilder.plan(ORIGIN, facing);
            BlockFace support = plan.signFacing().getOppositeFace();
            BlockPos supportPos = plan.signPos().add(support.getModX(), 0, support.getModZ());
            assertTrue(plan.ring().contains(supportPos), "unsupported sign for " + facing);
            assertFalse(plan.interior().contains(supportPos));
        }
    }

    @Test
    void cardinalCollapsesDiagonalsAndVerticalFacings() {
        assertEquals(BlockFace.EAST, PortalFrameBuilder.cardinal(BlockFace.NORTH_EAST));
        assertEquals(BlockFace.EAST, PortalFrameBuilder.cardinal(BlockFace.SOUTH_EAST));
        assertEquals(BlockFace.WEST, PortalFrameBuilder.cardinal(BlockFace.NORTH_WEST));
        assertEquals(BlockFace.NORTH, PortalFrameBuilder.cardinal(BlockFace.UP));
        assertEquals(BlockFace.NORTH, PortalFrameBuilder.cardinal(BlockFace.DOWN));
        assertEquals(BlockFace.NORTH, PortalFrameBuilder.cardinal(BlockFace.NORTH));
        assertEquals(BlockFace.SOUTH, PortalFrameBuilder.cardinal(BlockFace.SOUTH));
        assertEquals(BlockFace.EAST, PortalFrameBuilder.cardinal(BlockFace.EAST));
        assertEquals(BlockFace.WEST, PortalFrameBuilder.cardinal(BlockFace.WEST));
    }
}
