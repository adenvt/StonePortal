package dev.adenvt.stoneportal.portal;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.Axis;
import org.junit.jupiter.api.Test;

class PortalTravelerExitTest {

    @Test
    void yawPointsAwayFromThePortalOnAZPlane() {
        assertEquals(0.0F, PortalTraveler.yawFacing(Axis.Z, 1), "south side faces south");
        assertEquals(180.0F, PortalTraveler.yawFacing(Axis.Z, -1), "north side faces north");
    }

    @Test
    void yawPointsAwayFromThePortalOnAnXPlane() {
        assertEquals(270.0F, PortalTraveler.yawFacing(Axis.X, 1), "east side faces east");
        assertEquals(90.0F, PortalTraveler.yawFacing(Axis.X, -1), "west side faces west");
    }
}
