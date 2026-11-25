package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Axis;
import org.junit.jupiter.api.Test;

class TravelGeometryTest {

    private static PortalShape zPlane(int x, int y, int z, int width, int height) {
        return new PortalShape(
                new BlockPos(x, y, z), new BlockPos(x + width - 1, y + height - 1, z), Axis.Z, width, height);
    }

    private static PortalShape xPlane(int x, int y, int z, int width, int height) {
        return new PortalShape(
                new BlockPos(x, y, z), new BlockPos(x, y + height - 1, z + width - 1), Axis.X, width, height);
    }

    @Test
    void mapsTheColumnAndRowOntoThePartnerShapeOnAZPlane() {
        PortalShape from = zPlane(0, 64, 0, 4, 4);
        PortalShape to = zPlane(100, 70, 50, 6, 3);

        assertEquals(
                new BlockPos(102, 71, 50),
                TravelGeometry.destinationCell(from, to, 2.7D, 65.5D, 0.2D),
                "column 2, row 1 of the partner interior");
    }

    @Test
    void mapsTheColumnAndRowOntoThePartnerShapeOnAnXPlane() {
        PortalShape from = xPlane(0, 64, 0, 4, 4);
        PortalShape to = xPlane(200, 70, 300, 3, 3);

        assertEquals(
                new BlockPos(200, 71, 302),
                TravelGeometry.destinationCell(from, to, 0.4D, 65.5D, 2.7D),
                "column 2, row 1 of the partner interior");
    }

    @Test
    void clampsAPositionOutsideTheSourceShapeToTheNearestEdgeCell() {
        PortalShape from = zPlane(0, 64, 0, 4, 4);
        PortalShape to = zPlane(100, 70, 50, 6, 3);

        assertEquals(
                new BlockPos(100, 72, 50),
                TravelGeometry.destinationCell(from, to, -5.0D, 100.0D, 0.2D),
                "negative column and overshooting row clamp to 0 / height-1");
    }

    @Test
    void entrySideIsTheSignedSideOfAZPlane() {
        PortalShape shape = zPlane(0, 64, 0, 4, 4);

        assertEquals(1, TravelGeometry.entrySide(shape, 0.5D, 0.6D), "south of the plane");
        assertEquals(-1, TravelGeometry.entrySide(shape, 0.5D, 0.4D), "north of the plane");
    }

    @Test
    void entrySideIsTheSignedSideOfAnXPlane() {
        PortalShape shape = xPlane(0, 64, 0, 4, 4);

        assertEquals(1, TravelGeometry.entrySide(shape, 0.6D, 0.5D), "east of the plane");
        assertEquals(-1, TravelGeometry.entrySide(shape, 0.4D, 0.5D), "west of the plane");
    }
}
