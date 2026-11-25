package dev.adenvt.stoneportal.listener;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * A registered gate has three parts. Explosions and fire used to skip the sign, which left the frame and
 * the interior intact but destroyed the block that names the gate, so it silently deactivated.
 */
class PortalProtectionTest {

    @Test
    void protectsTheFrameRing() {
        assertTrue(BlockListener.isProtectedPart(false, true, false));
    }

    @Test
    void protectsTheInterior() {
        assertTrue(BlockListener.isProtectedPart(true, false, false));
    }

    @Test
    void protectsTheSign() {
        assertTrue(BlockListener.isProtectedPart(false, false, true), "the sign is part of the gate too");
    }

    @Test
    void ignoresBlocksOutsideTheGate() {
        assertFalse(BlockListener.isProtectedPart(false, false, false));
    }
}
